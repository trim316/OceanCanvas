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
        return regions(x,z,u,w,terrain,null);
    }
    static Set<String> regions(int x,int z,int u,int w,boolean terrain,StudioCanvas dimension){
        boolean studio=dimension!=null;
        var paths=new TreeSet<String>();
        if(terrain&&!studio)paths.addAll(List.of("oceancanvas-native/chunk-policy","oceancanvas-native/chunk-policy.id"));
        for(int j=z>>5;j<=w>>5;j++)for(int i=x>>5;i<=u>>5;i++)
            for(String kind:terrain?List.of("region","poi","entities"):List.of("entities"))
                paths.add((studio?dimension.path+"/":"dimensions/minecraft/overworld/")+kind+"/r."+i+"."+j+".mca");
        return paths;
    }
    static Path base(Path world){return world.resolve("oceancanvas-native/maintenance");}
    static void check(Path base)throws IOException{
        if(Files.notExists(base))return;
        try(var dirs=Files.newDirectoryStream(base,"txn-*")){
            for(var dir:dirs)if(!Files.notExists(dir.resolve("armed"),LinkOption.NOFOLLOW_LINKS))throw new IOException("Interrupted recovery. Restart server before continuing");
        }
    }
    static void startup(MinecraftServer server){
        Path world=world(server),root=base(world);
        if(Files.notExists(root))return;
        try(var dirs=Files.newDirectoryStream(root,"txn-*")){
            for(Path dir:dirs)if(!Files.notExists(dir.resolve("armed"),LinkOption.NOFOLLOW_LINKS))new RecoveryTransaction(world,dir).restore();
        }catch(Exception failure){throw new IllegalStateException("Recovery rollback failed. Keep server stopped",failure);}
    }
    static RecoveryTransaction begin(MinecraftServer s,Set<String> paths)throws Exception{
        Path world=world(s),root=base(world);
        check(root);
        s.getPlayerList().saveAll();
        if(!s.saveEverything(true,true,true))throw new IOException("Cannot save before recovery");
        var tx=new RecoveryTransaction(world,Files.createDirectory(root.resolve("txn-"+UUID.randomUUID())));
        directory(root.getParent());
        directory(root);
        long reserve=0;
        for(String name:paths){
            var path=tx.safe(name);
            String digest="-";
            if(!Files.notExists(path)){
                reserve=Math.max(reserve,Files.size(path));
                if(!Files.isRegularFile(path,LinkOption.NOFOLLOW_LINKS)||Files.getFileStore(world).getUsableSpace()<reserve+2*Files.size(path)+2_000_000_000L)
                    throw new IOException("Unsafe path or insufficient space");
                var copy=tx.folder.resolve(tx.entries.size()+".bak");
                digest=hash(path);
                duplicate(path,copy,digest);
                duplicate(path,tx.folder.resolve(tx.entries.size()+".bak.mirror"),digest);
            }
            tx.entries.add(digest+" "+name);
        }
        var list=tx.folder.resolve("manifest");
        Files.write(list,tx.entries,CREATE_NEW);sync(list);
        duplicate(list,tx.folder.resolve("manifest.mirror"),hash(list));
        var marker=tx.folder.resolve("ready");
        Files.writeString(marker,hash(list),CREATE_NEW);sync(marker);
        directory(tx.folder);
        Files.move(marker,tx.folder.resolve("armed"),ATOMIC_MOVE);
        directory(tx.folder);
        return tx;
    }
    Path safe(String name)throws IOException{
        if(!name.matches("dimensions/(minecraft/overworld|oceancanvas/(studio|canvas_[a-z][a-z0-9_]{0,31}))/(region|poi|entities)/r[.]-?[0-9]+[.]-?[0-9]+[.]mca|oceancanvas-native/chunk-policy([.]id)?|players/data/[a-f0-9-]{36}[.]dat(_old)?"))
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
    static void directory(Path dir)throws IOException{
        if(File.separatorChar=='/')try(var c=FileChannel.open(dir,READ)){c.force(true);}
    }
    private static void duplicate(Path source,Path destination,String digest)throws Exception{
        Files.copy(source,destination);
        sync(destination);
        if(!hash(destination).equals(digest))throw new IOException("Backup verification failed");
    }
    private Path verified(String name,String digest)throws Exception{
        for(String suffix:List.of("",".mirror")){
            var path=folder.resolve(name+suffix);
            try{
                if(Files.isRegularFile(path,LinkOption.NOFOLLOW_LINKS)&&hash(path).equals(digest))return path;
            }catch(IOException ignored){ /* Try the independent copy. */ }
        }
        throw new IOException("No intact recovery copy for "+name);
    }
    private void flushParents(Path target)throws IOException{
        for(Path p=target.getParent();!p.equals(world);p=p.getParent())
            if(!Files.notExists(p))directory(p);
        directory(world);
    }
    void commit()throws IOException{
        for(String line:entries){
            var target=safe(line.split(" ",2)[1]);
            if(!Files.notExists(target))sync(target);
            flushParents(target);
        }
        Files.move(folder.resolve("armed"),folder.resolve("committed"),ATOMIC_MOVE);
        directory(folder);
    }
    void restore()throws Exception{
        var marker=folder.resolve("armed");
        if(Files.isSymbolicLink(folder)||Files.isSymbolicLink(marker))throw new IOException("Unsafe journal");
        var sources=new HashMap<Integer,Path>();
        var manifest=verified("manifest",Files.readString(marker));
        var lines=Files.readAllLines(manifest);
        for(int i=0;i<lines.size();i++){
            var record=lines.get(i).split(" ",2);
            safe(record[1]);
            if(!record[0].equals("-"))sources.put(i,verified(i+".bak",record[0]));
        }
        for(int i=0;i<lines.size();i++){
            var record=lines.get(i).split(" ",2);
            Path target=safe(record[1]);
            if(record[0].equals("-")){
                if(!Files.notExists(target))Files.move(target,folder.resolve("created-"+i+"-"+UUID.randomUUID()),ATOMIC_MOVE);
            }else{
                Files.createDirectories(target.getParent());
                var tmp=Files.createTempFile(target.getParent(),"restore-",".tmp");
                try{
                    Files.copy(sources.get(i),tmp,REPLACE_EXISTING);sync(tmp);
                    if(!hash(tmp).equals(record[0]))throw new IOException("Rollback verification failed");
                    Files.move(tmp,target,REPLACE_EXISTING,ATOMIC_MOVE);
                }finally{Files.deleteIfExists(tmp);}
            }
            flushParents(target);
        }
        Files.move(marker,folder.resolve("rolled-back"),ATOMIC_MOVE);
        directory(folder);
        org.slf4j.LoggerFactory.getLogger("OceanCanvas").warn("OC rolled back interrupted recovery {} files",lines.size());
    }
}
