package net.oceancanvas.v2;

import java.io.*;
import java.nio.file.*;
import java.security.*;
import java.util.*;
import static java.nio.file.StandardCopyOption.*;

/** Only completed, row-major observations are durable. Outstanding reads are retried. */
record SurveyCheckpoint(byte[] codes,List<String> findings) {
    static String identity(Path root,Maintenance.Task task,byte[] receipt,CanvasGeometry bounds)throws Exception{
        var key=new StringBuilder(HexFormat.of().formatHex(receipt)).append(bounds).append(task);
        for(String file:List.of(RegionJob.LOCKS,RegionJob.VANILLA,ChunkJob.MASK,"protected.chunks")){
            Path source=root.getParent().resolve(file);
            key.append('/').append(Files.notExists(source)?"-":RecoveryTransaction.hash(source));
        }
        return key.toString();
    }
    private static byte[] checksum(byte[] data){
        try{return MessageDigest.getInstance("SHA-256").digest(data);}
        catch(NoSuchAlgorithmException impossible){throw new AssertionError(impossible);}
    }
    void write(Path path,String key)throws IOException{
        var bytes=new ByteArrayOutputStream();
        try(var out=new DataOutputStream(bytes)){
            out.writeInt(1);out.writeUTF(key);out.writeInt(codes.length);out.write(codes);
            out.writeInt(findings.size());
            for(String item:findings)out.writeUTF(item);
        }
        var tmp=Files.createTempFile(path.getParent(),"survey-",".tmp");
        try{
            var payload=bytes.toByteArray();
            try(var out=Files.newOutputStream(tmp)){
                out.write(checksum(payload));out.write(payload);
            }
            RecoveryTransaction.sync(tmp);
            Files.move(tmp,path,ATOMIC_MOVE,REPLACE_EXISTING);
        }finally{Files.deleteIfExists(tmp);}
    }
    static SurveyCheckpoint read(Path path,String key,int total)throws IOException{
        if(Files.notExists(path,LinkOption.NOFOLLOW_LINKS))return null;
        if(!Files.isRegularFile(path,LinkOption.NOFOLLOW_LINKS)||Files.size(path)>2_000_000)
            throw new IOException("Invalid survey checkpoint");
        var bytes=Files.readAllBytes(path);
        if(bytes.length<40)throw new IOException("Truncated survey checkpoint");
        var payload=Arrays.copyOfRange(bytes,32,bytes.length);
        if(!Arrays.equals(Arrays.copyOf(bytes,32),checksum(payload)))throw new IOException("Damaged survey checkpoint");
        try(var in=new DataInputStream(new ByteArrayInputStream(payload))){
            if(in.readInt()!=1||!in.readUTF().equals(key))return null;
            int count=in.readInt();
            if(count<1||count>=total)throw new IOException("Invalid survey position");
            var codes=in.readNBytes(count);
            for(byte code:codes)if(code<2||code>13)throw new IOException("Invalid survey code");
            int n=in.readInt();
            if(n<0||n>256)throw new IOException("Invalid survey findings");
            var details=new ArrayList<String>();
            for(int i=0;i<n;i++)details.add(in.readUTF());
            if(in.read()!=-1)throw new IOException("Unexpected survey data");
            return new SurveyCheckpoint(codes,List.copyOf(details));
        }
    }
}
