package net.oceancanvas.v2;

import java.io.IOException;
import java.util.UUID;
import net.minecraft.commands.arguments.IntegerArgument;
import net.minecraft.commands.arguments.StringArgument;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Only the server sends map data. Operator actions use permission-checked Brigadier commands. */
public record ManagerNetwork(int width, UUID revision, String grid, String zones, String health, String status, String message,
                             boolean operator, boolean open) implements CustomPacketPayload {
    public static final Type<ManagerNetwork> TYPE=new Type<>(Identifier.fromNamespaceAndPath("oceancanvas","manager_v4"));
    public static final StreamCodec<RegistryFriendlyByteBuf,ManagerNetwork> CODEC=StreamCodec.of(
        (buf,p)->{
            buf.writeInt(p.width); buf.writeUUID(p.revision); buf.writeUtf(p.grid,1600); buf.writeUtf(p.zones,27200); buf.writeUtf(p.health,4096);
            buf.writeUtf(p.status,512); buf.writeUtf(p.message,256);
            buf.writeBoolean(p.operator); buf.writeBoolean(p.open);
        },
        buf->new ManagerNetwork(buf.readInt(),buf.readUUID(),buf.readUtf(1600),buf.readUtf(27200),buf.readUtf(4096),
            buf.readUtf(512),buf.readUtf(256),buf.readBoolean(),buf.readBoolean()));
    @Override public Type<ManagerNetwork> type(){return TYPE;}

    public record Edit(UUID revision,String action,String name,byte[] mask) implements CustomPacketPayload {
        public static final Type<Edit> TYPE=new Type<>(Identifier.fromNamespaceAndPath("oceancanvas","edit_v3"));
        static final StreamCodec<RegistryFriendlyByteBuf,Edit> CODEC=StreamCodec.of(
            (b,e)->{b.writeUUID(e.revision);b.writeUtf(e.action,8);b.writeUtf(e.name,16);b.writeByteArray(e.mask);},
            b->new Edit(b.readUUID(),b.readUtf(8),b.readUtf(16),b.readByteArray(200)));
        @Override public Type<Edit> type(){return TYPE;}
    }
    private static void edit(CommandSourceStack src,Edit change){
        if(!NativeCanvas.admin(src) || !WorldHealth.get().writable(src)){reply(src,false,"Operator required",false);return;}
        var area=NativeCanvas.geometry();
        var session=NativeCanvas.session();
        int side=2*((area.radius()+511)/512);
        var bits=java.util.BitSet.valueOf(change.mask);
        if(bits.length()>side*side || bits.isEmpty()){reply(src,false,"Invalid selection",false);return;}
        if(change.action.equals("deep")){
            reply(src,false,WorldHealth.get().beginStored(src,true,bits),true);
            return;
        }
        if(change.action.equals("scan")){
            reply(src,false,WorldHealth.get().selected(src,bits),true);
            return;
        }
        var targets=new java.util.HashSet<RegionJob.Region>();
        bits.stream().forEach(i->targets.add(new RegionJob.Region(i%side-side/2,i/side-side/2)));
        try{
            session.completedIdentity();
            session.protection.update(area,targets,change.revision,change.action,change.name);
            reply(src,false,"Saved "+change.action+" for "+targets.size()+" region(s)",true);
        }catch(IOException|IllegalArgumentException ex){
            reply(src,false,ex instanceof IOException && ex.getMessage()!=null && ex.getMessage().startsWith("Stale")?
                "Stale selection. Review again.":"Edit refused. Check zone name and region files.",false);
        }
    }

    public static void register(){
        PayloadTypeRegistry.serverboundPlay().register(Edit.TYPE,Edit.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(TYPE,CODEC);
        PlanChannel.register();
        Projects.register();
        if(!NativeCanvas.enabled())return;
        ServerPlayNetworking.registerGlobalReceiver(Edit.TYPE,(p,ctx)->ctx.server().execute(()->{
            if(!ctx.player().hasDisconnected())edit(ctx.player().createCommandSourceStack(),p);
        }));
        WorldHealth.register();
        Maintenance.register();
        CommandRegistrationCallback.EVENT.register((d,r,e)->{
            var command=Commands.literal("manager").executes(c->reply(c.getSource(),true,"",true));

            command.then(Commands.literal("workflow").requires(NativeCanvas.adminPermission())
                .then(Commands.argument("request",StringArgument.greedyString()).executes(c->
                    Maintenance.command(c.getSource(),StringArgument.getString(c,"request")))));
            command.then(Commands.literal("health").requires(NativeCanvas.adminPermission())
                .then(Commands.argument("request",StringArgument.greedyString()).executes(c->{
                    var src=c.getSource();
                    String message=WorldHealth.get().request(src,StringArgument.getString(c,"request"));
                    return reply(src,false,message,true);
                })));
            command.then(Commands.literal("forecast").executes(c->{
                var source=c.getSource();
                String text=WorldHealth.get().telemetry(source);
                source.sendSuccess(()->net.minecraft.network.chat.Component.literal(text),false);
                return 1;
            }));
            command.then(Commands.literal("refresh").executes(c->reply(c.getSource(),false,"",true)));
            for(String name:new String[]{"pause","resume"}){
                command.then(Commands.literal(name).requires(NativeCanvas.adminPermission()).executes(c->{
                    int changed=NativeCanvas.session().pause(name.equals("pause"));
                    return reply(c.getSource(),false,changed==1?"Generation control updated":"Job is inactive",changed==1);
                }));
            }
            for(String action:new String[]{"protect","unlock"}){
                command.then(Commands.literal(action).requires(NativeCanvas.adminPermission())
                    .then(Commands.argument("x",IntegerArgument.integer(-20,19))
                    .then(Commands.argument("z",IntegerArgument.integer(-20,19))
                    .then(Commands.argument("revision",StringArgument.word()).executes(c->{
                        if(!WorldHealth.get().writable(c.getSource()))return reply(c.getSource(),false,"Read only",false);
                        var session=NativeCanvas.session();
                        try{
                            var target=new RegionJob.Region(IntegerArgument.getInteger(c,"x"),IntegerArgument.getInteger(c,"z"));
                            var expected=UUID.fromString(StringArgument.getString(c,"revision"));
                            session.completedIdentity();
                            session.protection.update(NativeCanvas.geometry(),target,expected,action.equals("protect"));
                            return reply(c.getSource(),false,"Region "+target+(action.equals("protect")?" protected":" unlocked"),true);
                        }catch(IOException|IllegalArgumentException ex){
                            return reply(c.getSource(),false,ex.getClass()==IOException.class?
                                ex.getMessage():"Check the region, revision and world storage.",false);
                        }
                    })))));
            }
            d.register(Commands.literal("oceancanvas").then(command));
        });
    }

    static int reply(CommandSourceStack src,boolean open,String message,boolean ok){
        return reply(src,open,message,ok,null);
    }
    static int reply(CommandSourceStack src,boolean open,String message,boolean ok,String previewMap){
        var s=NativeCanvas.session();
        var area=NativeCanvas.geometry();
        var health=WorldHealth.get().snapshot(src);
        if(previewMap!=null)health=previewMap+health.substring(health.indexOf('|'));
        var data=new ManagerNetwork(area.radius()*2,s.protection.revision(),
            s.protection.managerGrid(area,s.vanilla),s.protection.zones(area),health,s.status(),message,NativeCanvas.admin(src) && WorldHealth.get().writable(),open);
        var player=src.getPlayer();
        if(player!=null && ServerPlayNetworking.canSend(player,TYPE)){
            ServerPlayNetworking.send(player,data);
        }else{
            String summary=message+" "+data.status+" protected="+s.protection.locks().size()
                +" restored="+s.vanilla.size()+" revision="+data.revision;
            if(ok)src.sendSuccess(()->Component.literal(summary),false);
            else src.sendFailure(Component.literal(summary));
        }
        return ok?1:0;
    }
}
