package oceancanvas.tests;
import java.util.*;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.*;
import net.minecraft.server.level.*;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.*;
import net.minecraft.server.network.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.structure.BuiltinStructures;
import com.mojang.authlib.GameProfile;
public class GuardianTest implements ModInitializer {
    ServerPlayer player;
    int ticks;
    Set<UUID> previous=new HashSet<>();
    public void onInitialize() {
        ServerLifecycleEvents.SERVER_STARTED.register(s -> {
            var w=s.overworld();
            try {
                for(int i=13;i<=21;i++) for(int j=11;j<=19;j++) w.getChunk(i,j);
                for(var e:w.getAllEntities()) if(e.getType()==EntityTypes.GUARDIAN)previous.add(e.getUUID());
                var profile=new GameProfile(UUID.randomUUID(),"OceanObserver");
                player=new ServerPlayer(s,w,profile,ClientInformation.createDefault());
                var conn=new Connection(PacketFlow.SERVERBOUND) {
                    @Override public void send(Packet<?> packet,io.netty.channel.ChannelFutureListener l,boolean b) {}
                    @Override public boolean isConnected(){return true;}
                };
                player.connection=new ServerGamePacketListenerImpl(s,conn,player,CommonListenerCookie.createInitial(profile,false));
                player.snapTo(312.5,74,240.5);
                player.setGameMode(GameType.CREATIVE);
                player.getAbilities().flying=true;
                player.setNoGravity(true);
                w.addNewPlayer(player);
                System.out.println("TICK_TEST baseline="+previous.size()+" players="+w.players().size());
            } catch(Throwable t){t.printStackTrace();s.halt(false);}
        });
        ServerTickEvents.END_SERVER_TICK.register(s -> {
            var w=s.overworld();
            if(player==null)return;
            ticks++;
            var m=w.registryAccess().lookupOrThrow(Registries.STRUCTURE).getOrThrow(BuiltinStructures.OCEAN_MONUMENT).value();
            int spawned=0;
            for(var e:w.getAllEntities()) if(e.getType()==EntityTypes.GUARDIAN && !previous.contains(e.getUUID())
                && w.structureManager().getStructureAt(e.blockPosition(),m)!=null)spawned++;
            if(ticks%100==0) System.out.println("TICK_TEST tick="+ticks+" player="+player.blockPosition()+" spawned="+spawned);
            if(spawned>0 || ticks>=1200) {
                System.out.println("TICK_TEST_RESULT ticks="+ticks+" new_guardians="+spawned);
                w.removePlayerImmediately(player,Entity.RemovalReason.DISCARDED);
                player=null;
                s.halt(false);
            }
        });
    }
}
