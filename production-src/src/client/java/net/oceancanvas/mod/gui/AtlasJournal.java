package net.oceancanvas.mod.gui;

import java.nio.file.*;
import java.util.*;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.world.level.Level;

/** Client-local region visits and project photos, scoped to a world creation ID. */
final class AtlasJournal {
    private static Object connection;
    private static Path folder;
    private static String world,scope;
    private static BitSet explored=new BitSet(1600);
    private static int delay;
    private static String photo;
    private static boolean dirty;
    static void register(){
        ClientTickEvents.END_CLIENT_TICK.register(mc->{
            if(connection==null)return;
            if(connection!=mc.getConnection()){
                flush();connection=null;photo=null;folder=null;return;
            }
            if(mc.player==null||mc.level==null)return;
            if(!mc.level.dimension().identifier().toString().equals(scope))open(mc,world);
            if(folder==null)return;
            if(photo!=null && --delay<=0){
                String name=photo;photo=null;
                Screenshot.grab(folder.toFile(),name,mc.gameRenderer.mainRenderTarget(),1,
                    message->mc.execute(()->{if(mc.player!=null)mc.player.sendSystemMessage(message);}));
            }
            if(mc.player.tickCount%20!=0)return;
            int x=mc.player.getBlockX()>>9,z=mc.player.getBlockZ()>>9;
            if(x>=-20&&x<20&&z>=-20&&z<20){
                int k=(z+20)*40+x+20;
                if(!explored.get(k)){explored.set(k);dirty=true;}
            }
            if(dirty)flush();
        });
    }
    static void open(Minecraft mc,String id){
        if(mc.level==null)return;
        String key=mc.level.dimension().identifier().toString();
        if(connection==mc.getConnection()&&folder!=null&&key.equals(scope)&&id.equals(world))return;
        flush();
        world=id;scope=key;photo=null;folder=null;
        if(mc.level.dimension()!=Level.OVERWORLD&&!key.matches("oceancanvas:(studio|canvas_[a-z][a-z0-9_]{0,31})"))return;
        try{
            folder=mc.gameDirectory.toPath().resolve("oceancanvas/journal").resolve(UUID.fromString(id).toString());
            if(mc.level.dimension()!=Level.OVERWORLD)folder=folder.resolve(key.substring(12));
            Files.createDirectories(folder);
            Path path=folder.resolve("visited.bin");
            explored=Files.isRegularFile(path)&&Files.size(path)<=200?BitSet.valueOf(Files.readAllBytes(path)):new BitSet(1600);
            connection=mc.getConnection();dirty=false;
        }catch(Exception unavailable){connection=null;folder=null;}
    }
    private static void flush(){
        if(folder==null||!dirty)return;
        try{
            Path tmp=Files.createTempFile(folder,"visits-",".tmp");
            Files.write(tmp,explored.toByteArray());
            Files.move(tmp,folder.resolve("visited.bin"),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
            dirty=false;
        }catch(Exception unavailable){dirty=false;}
    }
    static boolean known(int x,int z){
        return folder!=null&&explored.get(((z>>9)+20)*40+(x>>9)+20);
    }
    static boolean capture(int id){
        if(folder==null)return false;
        photo="entry-"+id+"-"+UUID.randomUUID()+".png";
        delay=4;return true;
    }
    static List<Path> pictures(int id){
        if(folder==null)return List.of();
        try(var stream=Files.list(folder.resolve("screenshots"))){
            return stream.filter(p->Files.isRegularFile(p,LinkOption.NOFOLLOW_LINKS)&&p.getFileName().toString()
                .matches("entry-"+id+"-[a-f0-9-]{36}[.]png")).sorted().toList();
        }catch(Exception absent){return List.of();}
    }
}
