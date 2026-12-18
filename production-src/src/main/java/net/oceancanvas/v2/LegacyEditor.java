package net.oceancanvas.v2;

import com.google.gson.*;
import java.io.*;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;
import static java.nio.charset.StandardCharsets.UTF_8;

/** Immutable, content-scoped working editions. Original databases and conversion stay intact. */
final class LegacyEditor {
    private final Path base,dir,current;
    private int revision;
    LegacyEditor(Path base)throws Exception{
        this.base=base;
        dir=base.resolveSibling("editions-"+RecoveryTransaction.hash(base));
        if(Files.isSymbolicLink(dir))throw new IOException("Invalid editions directory");
        if(Files.exists(dir))try(var files=Files.newDirectoryStream(dir,"*.jsonl")){
            for(var file:files){
                if(!Files.isRegularFile(file,LinkOption.NOFOLLOW_LINKS))throw new IOException("Invalid edition");
                revision=Math.max(revision,Integer.parseInt(file.getFileName().toString().split("[.]")[0]));
            }
        }
        current=edition(revision);
    }
    Path edition(int n)throws IOException{
        if(n<0||n>revision)throw new IOException("Unknown edition");
        return n==0?base:dir.resolve(n+".jsonl");
    }
    String run(String[] a)throws Exception{
        if(a[1].equals("history"))return "Current edition "+revision+" (0 = original), "+dir.getFileName();
        if(a[1].equals("show")){
            int id=Integer.parseInt(a[2]),page=a.length>3?Integer.parseInt(a[3]):1;
            try(var lines=Files.lines(a.length>4?edition(Integer.parseInt(a[4])):current)){
                String line=lines.skip(id-1L).findFirst().orElseThrow();
                int start=Math.multiplyExact(page-1,400);
                return line.substring(start,Math.min(line.length(),start+400));
            }
        }
        boolean restore=a[1].equals("restore");
        int args=restore?3:5;
        if(a.length<args||a.length>args+1)throw new IOException("edit ROW PATH JSON [token] or restore REV [token]");
        int id=Integer.parseInt(a[2]);
        if(id<(restore?0:1))throw new IOException("Invalid index");
        Files.createDirectories(dir);
        var tmp=Files.createTempFile(dir,"draft-",".tmp");
        try{
            if(restore)Files.copy(edition(id),tmp,StandardCopyOption.REPLACE_EXISTING);
            else try(var reader=Files.newBufferedReader(current);var writer=Files.newBufferedWriter(tmp)){
                int index=0;
                for(String line;(line=reader.readLine())!=null;){
                    if(++index==id){
                        var row=JsonParser.parseString(line).getAsJsonObject();
                        var parent=(JsonElement)row;
                        var parts=("data"+(a[3].equals("/")?"":a[3])).split("/",-1);
                        if(!a[3].startsWith("/"))throw new IOException("Use /field/index");
                        for(int i=0;i<parts.length;i++){
                            String key=parts[i].replace("~1","/").replace("~0","~");
                            var child=parent.isJsonArray()?parent.getAsJsonArray().get(Integer.parseInt(key)):parent.getAsJsonObject().get(key);
                            if(child==null)throw new IOException("Missing field");
                            if(i==parts.length-1){
                                var value=JsonParser.parseString(a[4]);
                                if(!child.isJsonPrimitive()||!value.isJsonPrimitive()||kind(child)!=kind(value))
                                    throw new IOException("Keep original scalar type");
                                if(parent.isJsonArray())parent.getAsJsonArray().set(Integer.parseInt(key),value);
                                else parent.getAsJsonObject().add(key,value);
                            }
                            parent=child;
                        }
                        line=row.toString();
                    }
                    writer.write(line);writer.newLine();
                }
                if(index<id)throw new IOException("Missing row");
            }
            String identity=dir.getFileName()+":"+revision+":"+RecoveryTransaction.hash(current)+":"+RecoveryTransaction.hash(tmp);
            String token=HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(identity.getBytes(UTF_8))).substring(0,32);
            int next=Math.incrementExact(revision);
            if(a.length==args)return "Create records edition "+next+". Confirm "+token;
            if(!token.equals(a[args]))throw new IOException("Stale records edition");
            RecoveryTransaction.sync(tmp);
            Files.move(tmp,dir.resolve(next+".jsonl"),StandardCopyOption.ATOMIC_MOVE);
            RecoveryTransaction.directory(dir);
            return "Saved records edition "+next;
        }finally{Files.deleteIfExists(tmp);}
    }
    private static int kind(JsonElement e){
        var p=e.getAsJsonPrimitive();
        return p.isBoolean()?1:p.isNumber()?2:3;
    }
    String find(String text,int page)throws IOException{
        if(page<1||page>1000000)throw new IOException("Invalid page");
        var results=new ArrayList<String>();
        int id=0,skip=3*(page-1);
        try(var reader=Files.newBufferedReader(current)){
            for(String line;results.size()<3&&(line=reader.readLine())!=null;){
                id++;
                if(line.toLowerCase(Locale.ROOT).contains(text.toLowerCase(Locale.ROOT))&&skip--<=0)
                    results.add("#"+id+" "+line.substring(0,Math.min(line.length(),220)));
            }
        }
        return results.isEmpty()?"No more records":String.join(" | ",results);
    }
}
