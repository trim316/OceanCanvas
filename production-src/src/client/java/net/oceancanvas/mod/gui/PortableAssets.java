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
        if(pack.plans()!=null)for(var image:pack.plans().images())keys.add(image.assetId());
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
    static Path write(Path directory,String json,boolean images)throws Exception{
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
            }
            var target=directory.resolve("project-"+UUID.randomUUID()+".oceanproject");
            return Files.move(tmp,target);
        }finally{Files.deleteIfExists(tmp);}
    }
    static String read(Path path,boolean install,String approved)throws Exception{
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
                long left=LIMIT;
                var temp=new ArrayList<Path>();
                try{
                    for(ZipEntry entry;(entry=zip.getNextEntry())!=null;){
                        String name=entry.getName();
                        if(!name.matches("[0-9a-f]{64}[.](png|jpg)")||!pending.remove(name.substring(0,64)))
                            throw new IOException("Unexpected entry");
                        Path file=install?Files.createTempFile("oc-ref-",name.substring(64)):null;
                        if(install)temp.add(file);
                        try(var out=install?Files.newOutputStream(file):OutputStream.nullOutputStream()){
                            left=copy(zip,out,left,name.substring(0,64));
                        }
                    }
                    if(!pending.isEmpty())throw new IOException("Incomplete package");
                    for(Path file:temp)OceanCanvasReferenceAssetStore.importImage(file);
                }finally{for(Path file:temp)Files.deleteIfExists(file);}
                return json;
            }
        }
    }
}
