package net.oceancanvas.v2;

import java.io.IOException;
import java.util.UUID;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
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
public record ManagerNetwork(int width, UUID revision, String grid, String status, String message,
                             boolean operator, boolean open) implements CustomPacketPayload {
    public static final Type<ManagerNetwork> TYPE=new Type<>(Identifier.fromNamespaceAndPath("oceancanvas","manager_v1"));
    public static final StreamCodec<RegistryFriendlyByteBuf,ManagerNetwork> CODEC=StreamCodec.of(
        (buf,p)->{
            buf.writeInt(p.width); buf.writeUUID(p.revision); buf.writeUtf(p.grid,1600);
            buf.writeUtf(p.status,512); buf.writeUtf(p.message,256);
            buf.writeBoolean(p.operator); buf.writeBoolean(p.open);
        },
        buf->new ManagerNetwork(buf.readInt(),buf.readUUID(),buf.readUtf(1600),
            buf.readUtf(512),buf.readUtf(256),buf.readBoolean(),buf.readBoolean()));
    @Override public Type<ManagerNetwork> type(){return TYPE;}

    public static void register(){
        PayloadTypeRegistry.clientboundPlay().register(TYPE,CODEC);
        if(!NativeCanvas.enabled())return;
        CommandRegistrationCallback.EVENT.register((d,r,e)->{
            var command=Commands.literal("manager").executes(c->reply(c.getSource(),true,"",true));
            command.then(Commands.literal("refresh").executes(c->reply(c.getSource(),false,"",true)));
            for(String name:new String[]{"pause","resume"}){
                command.then(Commands.literal(name).requires(NativeCanvas::admin).executes(c->{
                    int changed=NativeCanvas.session().pause(name.equals("pause"));
                    return reply(c.getSource(),false,changed==1?"Generation control updated":"Job is inactive",changed==1);
                }));
            }
            for(String action:new String[]{"protect","unlock"}){
                command.then(Commands.literal(action).requires(NativeCanvas::admin)
                    .then(Commands.argument("x",IntegerArgumentType.integer(-20,19))
                    .then(Commands.argument("z",IntegerArgumentType.integer(-20,19))
                    .then(Commands.argument("revision",StringArgumentType.word()).executes(c->{
                        var session=NativeCanvas.session();
                        try{
                            var target=new RegionJob.Region(IntegerArgumentType.getInteger(c,"x"),IntegerArgumentType.getInteger(c,"z"));
                            var expected=UUID.fromString(StringArgumentType.getString(c,"revision"));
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

    private static int reply(CommandSourceStack src,boolean open,String message,boolean ok){
        var s=NativeCanvas.session();
        var area=NativeCanvas.geometry();
        var data=new ManagerNetwork(area.maxXExclusive()*2,s.protection.revision(),
            s.protection.grid(area,s.vanilla),s.status(),message,NativeCanvas.admin(src),open);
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
