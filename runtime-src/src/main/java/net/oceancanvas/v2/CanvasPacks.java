package net.oceancanvas.v2;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;
import static java.nio.charset.StandardCharsets.UTF_8;

/** Only explicitly created packs can enroll a new dimension. */
final class CanvasPacks {
    private static final String PREFIX="OceanCanvas-extra-";
    static Map<String,StudioCanvas> load(Path world,StudioCanvas studio)throws Exception{
        var result=new TreeMap<String,StudioCanvas>();
        result.put(studio.id,studio);
        Path folder=world.resolve("datapacks");
        if(Files.notExists(folder))return Map.copyOf(result);
        try(var files=Files.newDirectoryStream(folder,PREFIX+"*.zip")){
            for(Path p:files){
                String filename=p.getFileName().toString();
                String key=filename.substring(PREFIX.length(),filename.length()-4);
                if(!key.matches("[a-z][a-z0-9_]{0,31}")||!Files.isRegularFile(p,LinkOption.NOFOLLOW_LINKS))
                    throw new IOException("Invalid canvas pack "+filename);
                try(var zip=new ZipFile(p.toFile())){
                    var entry=zip.getEntry("oceancanvas.width");
                    if(entry==null||entry.getSize()<2||entry.getSize()>5||zip.getEntry(resource(key))==null)
                        throw new IOException("Incomplete canvas pack "+filename);
                    int r=radius(new String(zip.getInputStream(entry).readNBytes(5),UTF_8));
                    var canvas=new StudioCanvas(world,new CanvasGeometry(-r,-r,r,r),"canvas_"+key);
                    result.put(canvas.id,canvas);
                }
            }
        }
        return Map.copyOf(result);
    }
    private static String resource(String key){return "data/oceancanvas/dimension/canvas_"+key+".json";}
    private static int radius(String width)throws IOException{
        int n=Integer.parseInt(width);
        if(n<32||n>20000||n%2!=0)throw new IOException("Even width 32..20000 required");
        return n/2;
    }
    private static void entry(ZipOutputStream out,String name,String text)throws IOException{
        out.putNextEntry(new ZipEntry(name));
        out.write(text.getBytes(UTF_8));out.closeEntry();
    }
    static String create(Path world,String[] args)throws Exception{
        if((args.length!=3&&args.length!=4)||!args[1].matches("[a-z][a-z0-9_]{0,31}"))
            throw new IOException("create NAME WIDTH [token]");
        String key=args[1];
        int width=2*radius(args[2]);
        var target=world.resolve("datapacks").resolve(PREFIX+key+".zip");
        for(Path path:List.of(target,world.resolve("dimensions/oceancanvas/canvas_"+key),world.resolve("oceancanvas-native/canvas_"+key)))
            if(!Files.notExists(path,LinkOption.NOFOLLOW_LINKS))throw new IOException("Canvas already exists");
        String token=StudioCanvas.hash(target+" "+width+" "+Arrays.toString(NativeCanvas.session().completedIdentity())).substring(0,32);
        if(args.length==3)return "Create oceancanvas:canvas_"+key+" width "+width+". Confirm "+token;
        if(!args[3].equals(token))throw new IOException("Stale creation");
        var bytes=new ByteArrayOutputStream();
        try(var out=new ZipOutputStream(bytes)){
            entry(out,"oceancanvas.width",Integer.toString(width));
            entry(out,"pack.mcmeta","""
                {"pack":{"description":"OceanCanvas extra dimension","min_format":[129,0],"max_format":[129,0]}}
                """);
            entry(out,resource(key),"""
                {"type":"minecraft:overworld","generator":{"type":"minecraft:noise","settings":"minecraft:overworld","biome_source":{"type":"minecraft:multi_noise","preset":"minecraft:overworld"}}}
                """);
        }
        Files.createDirectories(target.getParent());
        Expansion.publish(target,bytes.toByteArray());
        return "Created oceancanvas:canvas_"+key+". Restart server";
    }
}
