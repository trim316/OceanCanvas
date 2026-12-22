package net.oceancanvas.mod.gui;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.*;
import java.util.*;
import java.util.zip.*;
import net.oceancanvas.mod.planning.OceanCanvasReferenceAssetStore;
import net.oceancanvas.v2.Projects;

/** Optional offline client accessory. Only validated project JSON travels to the server. */
final class PortableAssets {
    static final int LIMIT=128*1024*1024;
    static final int JSON_LIMIT=480000;
    private static Set<String> keys(Projects.Package pack){
        Set<String> keys=new LinkedHashSet<>();
        for(var sheet:pack.layers())for(var image:sheet.images())keys.add(image.assetId());
        return keys;
    }
    private static long copy(InputStream in,OutputStream out,long left,String expected)throws Exception{
        var sha=MessageDigest.getInstance("SHA-256");
        byte[] buf=new byte[32768];
        for(int n;(n=in.read(buf))!=-1;){
            left-=n;
            if(left<0)throw new IOException("Image budget exceeded");
            sha.update(buf,0,n);
            out.write(buf,0,n);
        }
        if(!HexFormat.of().formatHex(sha.digest()).equals(expected))throw new IOException("Image hash differs");
        return left;
    }
    private static Set<String> galleries(Projects.Package pack){
        var ids=new HashSet<String>();
        if(pack.timeline()!=null)for(var frame:Projects.history(pack).history())for(var item:frame.items()){
            String scope=item.worldKey().equals("minecraft:overworld")?"":item.worldKey().substring(12)+"/";
            ids.add(scope+"screenshots/entry-"+item.id()+"-");
        }
        return ids;
    }
    private static boolean picture(String relative,Set<String> ids){
        return relative.matches("(?:(studio|canvas_[a-z][a-z0-9_]{0,31})/)?screenshots/entry-[0-9]+-[0-9a-f-]{36}[.]png")
            &&ids.contains(relative.substring(0,relative.length()-40));
    }
    private static Path journal(Path directory,String world){
        return directory.getParent().resolve("journal").resolve(UUID.fromString(world).toString());
    }
    private static long photos(ZipOutputStream zip,Path root,Projects.Package pack,long left)throws Exception{
        var ids=galleries(pack);
        if(!Files.isDirectory(root,LinkOption.NOFOLLOW_LINKS))return left;
        try(var files=Files.walk(root,3)){
            var it=files.iterator();
            int count=0;
            while(it.hasNext()){
                Path file=it.next();
                String name=root.relativize(file).toString().replace(File.separatorChar,'/');
                if(!picture(name,ids)||!Files.isRegularFile(file,LinkOption.NOFOLLOW_LINKS))continue;
                if(++count>1024||Files.size(file)>Math.min(left,32L*1024*1024))throw new IOException("Gallery limit");
                byte[] bytes=Files.readAllBytes(file);
                String hash=HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
                zip.putNextEntry(new ZipEntry("photos/"+hash+"/"+name));
                zip.write(bytes);zip.closeEntry();left-=bytes.length;
            }
        }
        return left;
    }
    static Path write(Path directory,String json,boolean images)throws Exception{
        return write(directory,json,images,null);
    }
    static Path write(Path directory,String json,boolean images,String world)throws Exception{
        var pack=Projects.unpack(json);
        Files.createDirectories(directory);
        var tmp=Files.createTempFile(directory,"transfer-",".part");
        try{
            if(!images)Files.writeString(tmp,json);
            else try(var zip=new ZipOutputStream(new BufferedOutputStream(Files.newOutputStream(tmp)))){
                zip.putNextEntry(new ZipEntry("project.json"));
                zip.write(json.getBytes(StandardCharsets.UTF_8));
                zip.closeEntry();
                long left=LIMIT;
                for(String id:keys(pack)){
                    Path folder=OceanCanvasReferenceAssetStore.root().resolve(id);
                    if(Files.isSymbolicLink(folder))throw new IOException("Linked folder");
                    String ext=Files.isRegularFile(folder.resolve("source.png"))?".png":".jpg";
                    Path source=folder.resolve("source"+ext);
                    if(!Files.isRegularFile(source,LinkOption.NOFOLLOW_LINKS))throw new IOException("Relink missing original");
                    zip.putNextEntry(new ZipEntry(id+ext));
                    try(var in=Files.newInputStream(source)){left=copy(in,zip,left,id);}
                    zip.closeEntry();
                }
                if(pack.timeline()!=null)photos(zip,journal(directory,world),pack,left);
            }
            var target=directory.resolve("project-"+UUID.randomUUID()+".oceanproject");
            return Files.move(tmp,target);
        }finally{Files.deleteIfExists(tmp);}
    }
    static String read(Path path,boolean install,String approved)throws Exception{
        return read(path,install,approved,null);
    }
    static String read(Path path,boolean install,String approved,Path gallery)throws Exception{
        if(!path.toString().endsWith(".oceanproject")||!Files.isRegularFile(path,LinkOption.NOFOLLOW_LINKS)
            || Files.size(path)>LIMIT+2L*1024*1024)throw new IOException("Package size");
        try(var raw=new BufferedInputStream(Files.newInputStream(path))){
            raw.mark(4);
            boolean archive=raw.read()=='P'&&raw.read()=='K';
            raw.reset();
            try(var zip=new ZipInputStream(raw)){
                if(archive){
                    var entry=zip.getNextEntry();
                    if(entry==null||!entry.getName().equals("project.json"))throw new IOException("Missing project");
                }
                byte[] bytes=(archive?zip:raw).readNBytes(JSON_LIMIT+1);
                if(bytes.length>JSON_LIMIT)throw new IOException("Project size");
                var json=StandardCharsets.UTF_8.newDecoder().decode(java.nio.ByteBuffer.wrap(bytes)).toString();
                var pack=Projects.unpack(json);
                if(install&&!json.equals(approved))throw new IOException("File changed");
                if(!archive)return json;
                Set<String> pending=keys(pack);
                var ids=galleries(pack);
                var pictures=new LinkedHashMap<String,Path>();
                long left=LIMIT;
                var temp=new ArrayList<Path>();
                try{
                    for(ZipEntry entry;(entry=zip.getNextEntry())!=null;){
                        String name=entry.getName();
                        if(name.startsWith("photos/")){
                            String[] parts=name.split("/",3);
                            if(parts.length!=3||!parts[1].matches("[a-f0-9]{64}")||!picture(parts[2],ids)
                                ||pictures.containsKey(parts[2])||pictures.size()>=1024)throw new IOException("Invalid gallery");
                            long before=Math.min(left,32L*1024*1024);
                            Path png=Files.createTempFile("oc-photo-",".png");temp.add(png);
                            try(var out=Files.newOutputStream(png)){
                                left-=before-copy(zip,out,before,parts[1]);
                            }
                            try(var header=new DataInputStream(Files.newInputStream(png))){
                                if(header.readLong()!=0x89504e470d0a1a0aL)throw new IOException("Not PNG");
                            }
                            pictures.put(parts[2],png);continue;
                        }
                        if(!name.matches("[0-9a-f]{64}[.](png|jpg)")||!pending.remove(name.substring(0,64)))
                            throw new IOException("Unexpected entry");
                        Path file=install?Files.createTempFile("oc-ref-",name.substring(64)):null;
                        if(install)temp.add(file);
                        try(var out=install?Files.newOutputStream(file):OutputStream.nullOutputStream()){
                            left=copy(zip,out,left,name.substring(0,64));
                        }
                    }
                    if(!pending.isEmpty())throw new IOException("Incomplete package");
                    if(install&&gallery==null)for(Path file:temp)if(!pictures.containsValue(file))OceanCanvasReferenceAssetStore.importImage(file);
                    if(install&&gallery!=null)for(var item:pictures.entrySet()){
                        Path target=gallery.resolve(item.getKey());
                        for(Path dir=target.getParent();dir!=null&&!dir.equals(gallery.getParent().getParent());dir=dir.getParent())
                            if(Files.isSymbolicLink(dir))throw new IOException("Linked gallery");
                        Files.createDirectories(target.getParent());
                        if(Files.notExists(target,LinkOption.NOFOLLOW_LINKS))Files.copy(item.getValue(),target);
                        else if(!Files.isRegularFile(target,LinkOption.NOFOLLOW_LINKS)||Files.mismatch(item.getValue(),target)!=-1)
                            throw new IOException("Conflicting photo");
                    }
                }finally{for(Path file:temp)Files.deleteIfExists(file);}
                return json;
            }
        }
    }
}
