package net.oceancanvas.v2;

import java.nio.channels.FileChannel;
import java.nio.file.*;
import java.util.*;
import java.io.*;
import java.security.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;
import static java.nio.file.StandardOpenOption.*;
import static java.nio.file.StandardCopyOption.*;

/** A flushed before-image for each affected file. Restore before level storage opens. */
final class RecoveryTransaction {
    private final Path world,folder;
    private final List<String> entries=new ArrayList<>();
    private RecoveryTransaction(Path world,Path folder){this.world=world;this.folder=folder;}
    private static Path world(MinecraftServer server){return server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();}
    static Set<String> regions(int x,int z,int u,int w,boolean terrain){
        var paths=new TreeSet<String>();
        if(terrain)paths.addAll(List.of("oceancanvas-native/chunk-policy","oceancanvas-native/chunk-policy.id"));
        for(int j=z>>5;j<=w>>5;j++)for(int i=x>>5;i<=u>>5;i++)
            for(String kind:terrain?List.of("region","poi","entities"):List.of("entities"))
                paths.add("dimensions/minecraft/overworld/"+kind+"/r."+i+"."+j+".mca");
        return paths;
    }
    static Path base(Path world){return world.resolve("oceancanvas-native/maintenance");}
    static void check(Path base)throws IOException{
        if(Files.notExists(base))return;
        try(var dirs=Files.newDirectoryStream(base,"txn-*")){
            for(var dir:dirs)if(Files.exists(dir.resolve("armed")))throw new IOException("Interrupted recovery. Restart server before continuing");
        }
    }
    static void startup(MinecraftServer server){
        Path world=world(server),root=base(world);
        if(Files.notExists(root))return;
        try(var dirs=Files.newDirectoryStream(root,"txn-*")){
            for(Path dir:dirs)if(Files.exists(dir.resolve("armed")))new RecoveryTransaction(world,dir).restore();
        }catch(Exception failure){throw new IllegalStateException("Recovery rollback failed. Keep server stopped",failure);}
    }
    static RecoveryTransaction begin(MinecraftServer s,Set<String> paths)throws Exception{
        Path world=world(s),root=base(world);
        check(root);
        s.getPlayerList().saveAll();
        if(!s.saveEverything(true,true,true))throw new IOException("Cannot save before recovery");
        var tx=new RecoveryTransaction(world,Files.createDirectory(root.resolve("txn-"+UUID.randomUUID())));
        for(String name:paths){
            var path=tx.safe(name);
            String digest="-";
            if(!Files.notExists(path)){
                if(!Files.isRegularFile(path,LinkOption.NOFOLLOW_LINKS)||Files.getFileStore(world).getUsableSpace()<Files.size(path)+2_000_000_000L)
                    throw new IOException("Unsafe path or insufficient space");
                var copy=tx.folder.resolve(tx.entries.size()+".bak");
                Files.copy(path,copy);sync(copy);digest=hash(copy);
            }
            tx.entries.add(digest+" "+name);
        }
        var list=tx.folder.resolve("manifest");
        Files.write(list,tx.entries,CREATE_NEW);sync(list);
        var marker=tx.folder.resolve("ready");
        Files.writeString(marker,hash(list),CREATE_NEW);sync(marker);
        Files.move(marker,tx.folder.resolve("armed"),ATOMIC_MOVE);
        return tx;
    }
    Path safe(String name)throws IOException{
        if(!name.matches("dimensions/minecraft/overworld/(region|poi|entities)/r[.]-?[0-9]+[.]-?[0-9]+[.]mca|oceancanvas-native/chunk-policy([.]id)?|players/data/[a-f0-9-]{36}[.]dat(_old)?"))
            throw new IOException("Invalid recovery path");
        var path=world.resolve(name);
        for(var p=path;!p.equals(world);p=p.getParent())if(Files.isSymbolicLink(p))throw new IOException("Link in recovery path");
        return path;
    }
    static void sync(Path p)throws IOException{
        try(var c=FileChannel.open(p,WRITE)){c.force(true);}
    }
    static String hash(Path file)throws Exception{
        var d=MessageDigest.getInstance("SHA-256");
        try(var in=new DigestInputStream(Files.newInputStream(file),d)){in.transferTo(OutputStream.nullOutputStream());}
        return HexFormat.of().formatHex(d.digest());
    }
    void commit()throws IOException{
        Files.move(folder.resolve("armed"),folder.resolve("committed"),ATOMIC_MOVE);
    }
    void restore()throws Exception{
        var marker=folder.resolve("armed");
        var manifest=folder.resolve("manifest");
        if(!hash(manifest).equals(Files.readString(marker)))throw new IOException("Damaged recovery manifest");
        var lines=Files.readAllLines(manifest);
        for(int i=0;i<lines.size();i++){
            var record=lines.get(i).split(" ",2);
            safe(record[1]);
            if(!record[0].equals("-")&&!hash(folder.resolve(i+".bak")).equals(record[0]))throw new IOException("Damaged recovery backup");
        }
        for(int i=0;i<lines.size();i++){
            var record=lines.get(i).split(" ",2);
            Path target=safe(record[1]);
            if(record[0].equals("-")){
                if(Files.exists(target))Files.move(target,folder.resolve("created-"+i+"-"+UUID.randomUUID()),ATOMIC_MOVE);
            }else{
                Files.createDirectories(target.getParent());
                var tmp=Files.createTempFile(target.getParent(),"restore-",".tmp");
                Files.copy(folder.resolve(i+".bak"),tmp,REPLACE_EXISTING);sync(tmp);
                Files.move(tmp,target,REPLACE_EXISTING,ATOMIC_MOVE);
            }
        }
        Files.move(marker,folder.resolve("rolled-back"),ATOMIC_MOVE);
        org.slf4j.LoggerFactory.getLogger("OceanCanvas").warn("OC rolled back interrupted recovery {} files",lines.size());
    }
}
