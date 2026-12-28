package net.oceancanvas.v2;

import java.io.*;
import java.nio.file.*;
import java.nio.channels.FileChannel;
import java.util.*;
import java.util.zip.*;
import net.oceancanvas.v2.RegionJob.Region;

/** Immutable in-memory snapshot of imported chunk locks, independent of named region locks. */
final class ChunkLocks {
    static final String FILE="protected.chunks";
    private static final int LIMIT=1250*1250,MAX=(LIMIT+7)/8+12;
    private final BitSet chunks;
    private final BitSet regions=new BitSet(1600);

    ChunkLocks(BitSet source){
        if(source.length()>LIMIT)throw new IllegalArgumentException("Chunk mask too large");
        chunks=(BitSet)source.clone();
        for(int i=source.nextSetBit(0);i>=0;i=source.nextSetBit(i+1))
            regions.set(index((i%1250-625)>>5,(i/1250-625)>>5));
    }
    private static int index(int x,int z){return (z+20)*40+x+20;}
    boolean intersects(Region r){return regions.get(index(r.x(),r.z()));}
    boolean has(int x,int z){return ChunkJob.has(chunks,x,z);}
    BitSet copy(){return (BitSet)chunks.clone();}
    boolean empty(){return chunks.isEmpty();}
    boolean same(ChunkLocks other){return chunks.equals(other.chunks);}

    static ChunkLocks read(Path file)throws IOException{
        if(Files.notExists(file,LinkOption.NOFOLLOW_LINKS))return new ChunkLocks(new BitSet());
        if(!Files.isRegularFile(file,LinkOption.NOFOLLOW_LINKS)||Files.size(file)>MAX)
            throw new IOException("Invalid chunk lock file");
        return decode(Files.readAllBytes(file));
    }
    static ChunkLocks read(ZipFile zip)throws IOException{
        var entry=zip.getEntry(RegionJob.DIR+FILE);
        if(entry==null)return new ChunkLocks(new BitSet());
        try(var stream=zip.getInputStream(entry)){return decode(stream.readNBytes(MAX+1));}
    }
    private static ChunkLocks decode(byte[] bytes)throws IOException{
        if(bytes.length<12||bytes.length>MAX)throw new IOException("Invalid chunk lock size");
        var in=new DataInputStream(new ByteArrayInputStream(bytes));
        if(in.readInt()!=1)throw new IOException("Unsupported chunk locks");
        long expected=in.readLong();
        var data=in.readAllBytes();
        var crc=new CRC32();crc.update(data);
        if(crc.getValue()!=expected)throw new IOException("Damaged chunk locks");
        var bits=BitSet.valueOf(data);
        if(bits.length()>LIMIT)throw new IOException("Outside canvas");
        return new ChunkLocks(bits);
    }
    void write(Path path)throws IOException{
        var data=chunks.toByteArray();
        var crc=new CRC32();crc.update(data);
        var tmp=Files.createTempFile(path.getParent(),"chunk-lock-",".tmp");
        try{
            try(var out=new DataOutputStream(Files.newOutputStream(tmp))){
                out.writeInt(1);out.writeLong(crc.getValue());out.write(data);
            }
            try(var channel=FileChannel.open(tmp,StandardOpenOption.WRITE)){channel.force(true);}
            Files.move(tmp,path,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
        }finally{Files.deleteIfExists(tmp);}
    }
}
