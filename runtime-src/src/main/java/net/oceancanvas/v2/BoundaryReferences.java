package net.oceancanvas.v2;

import java.io.*;
import java.nio.ByteBuffer;
import java.util.*;
import java.util.zip.*;

/** Standalone Java archive preview. Minecraft classes are unavailable in the offline tool. */
final class BoundaryReferences {
    private static final int MAX_NBT=16*1024*1024;
    private final RegionJob.Region target;
    private final Set<String> crossings=new TreeSet<>();

    private BoundaryReferences(RegionJob.Region target) { this.target=target; }

    static Set<String> scan(ZipFile zip,RegionJob.Region target) throws IOException {
        var scan=new BoundaryReferences(target);
        for(int x=target.x()-1;x<=target.x()+1;x++)
            for(int z=target.z()-1;z<=target.z()+1;z++)
                scan.inspect(zip,x,z);
        return Collections.unmodifiableSet(scan.crossings);
    }

    private BitSet mask;
    private final Map<RegionJob.Region,BitSet> halo=new HashMap<>();
    static Set<String> scan(ZipFile zip,BitSet mask)throws IOException{
        var scan=new BoundaryReferences(null);
        scan.mask=mask;
        for(int k:mask.stream().toArray()){
            int x=k%1250-625,z=k/1250-625;
            for(int j=z-8;j<=z+8;j++)for(int i=x-8;i<=x+8;){
                int end=Math.min(x+8,i|31);
                if((i>>5)<-20||(i>>5)>19||(j>>5)<-20||(j>>5)>19)throw new IOException("Outside safe inspection range");
                scan.halo.computeIfAbsent(new RegionJob.Region(i>>5,j>>5),r->new BitSet())
                    .set((j&31)*32+(i&31),(j&31)*32+(end&31)+1);
                i=end+1;
            }
        }
        for(var r:scan.halo.keySet())scan.inspect(zip,r.x(),r.z());
        return scan.crossings;
    }

    private boolean selected(int x,int z) {
        if(mask!=null)return ChunkJob.has(mask,x,z);
        return x>>5==target.x() && z>>5==target.z();
    }

    private void inspect(ZipFile zip,int rx,int rz) throws IOException {
        var e=zip.getEntry("dimensions/minecraft/overworld/region/r."+rx+"."+rz+".mca");
        if(e==null || e.getSize()<8192 || e.getSize()>128L*1024*1024)
            throw new IOException("Cannot inspect surrounding region "+rx+","+rz);
        byte[] data;
        try(var stream=new CheckedInputStream(zip.getInputStream(e),new CRC32())) {
            data=stream.readNBytes((int)e.getSize()+1);
            if(data.length!=e.getSize() || stream.getChecksum().getValue()!=e.getCrc())
                throw new IOException("Damaged region");
        }
        ByteBuffer buf=ByteBuffer.wrap(data);
        for(int i=0;i<1024;i++) {
            int x=rx*32+i%32,z=rz*32+i/32;
            if(mask!=null){if(!halo.get(new RegionJob.Region(rx,rz)).get(i))continue;}else{
            int dx=x-target.x()*32,dz=z-target.z()*32;
            // Reference generation has an eight-chunk radius on either side.
            if(dx< -8 || dx>39 || dz< -8 || dz>39) continue;
            }
            int address=buf.getInt(i*4);
            long offset=(address>>>8)*4096L;
            if(offset<8192 || offset+5>data.length) throw new IOException("Missing chunk "+x+","+z);
            int n=buf.getInt((int)offset);
            if(n<2 || n+4L>(address&255)*4096L || offset+4+n>data.length || data[(int)offset+4]!=2)
                throw new IOException("Invalid zlib chunk "+x+","+z);
            try(var stream=new InflaterInputStream(new ByteArrayInputStream(data,(int)offset+5,n-1))) {
                byte[] raw=stream.readNBytes(MAX_NBT+1);
                if(raw.length>MAX_NBT) throw new IOException("Oversize NBT");
                parse(raw,x,z);
            }
        }
    }

    private void parse(byte[] bytes,int x,int z) throws IOException {
        try(var in=new DataInputStream(new ByteArrayInputStream(bytes))) {
            if(in.readUnsignedByte()!=10 || !in.readUTF().isEmpty()) throw new IOException("Unexpected NBT root");
            boolean seenX=false,seenZ=false,seenReferences=false;
            for(int kind;(kind=in.readUnsignedByte())!=0;) {
                String name=in.readUTF();
                if(kind==3 && name.equals("xPos")) seenX=in.readInt()==x;
                else if(kind==3 && name.equals("zPos")) seenZ=in.readInt()==z;
                else if(kind==10 && name.equals("structures")) {
                    for(int t;(t=in.readUnsignedByte())!=0;) {
                        String key=in.readUTF();
                        if(t==10 && key.equals("References")) {
                            seenReferences=true;
                            references(in,selected(x,z));
                        } else skip(in,t,0);
                    }
                } else skip(in,kind,0);
            }
            if(!seenX || !seenZ || !seenReferences || in.available()!=0)
                throw new IOException("Incomplete structure metadata at "+x+","+z);
        }
    }

    private void references(DataInputStream in,boolean inside) throws IOException {
        for(int t;(t=in.readUnsignedByte())!=0;) {
            if(t!=12) throw new IOException("Expected packed start positions");
            String id=in.readUTF();
            for(int n=count(in);n>0;n--) {
                long packed=in.readLong();
                int x=(int)packed,z=(int)(packed>>>32);
                if(selected(x,z)!=inside)
                    crossings.add(id+" start chunk "+x+","+z);
            }
        }
    }

    private static int count(DataInputStream in) throws IOException {
        int size=in.readInt();
        if(size<0 || size>in.available()) throw new IOException("Invalid tag length");
        return size;
    }

    private static void skip(DataInputStream in,int type,int depth) throws IOException {
        if(depth>128) throw new IOException("Excessive NBT depth");
        switch(type) {
            case 1 -> in.skipNBytes(1);
            case 2 -> in.skipNBytes(2);
            case 3,5 -> in.skipNBytes(4);
            case 4,6 -> in.skipNBytes(8);
            case 7 -> in.skipNBytes(count(in));
            case 8 -> in.skipNBytes(in.readUnsignedShort());
            case 9 -> {
                int child=in.readUnsignedByte();
                for(int n=count(in);n>0;n--) skip(in,child,depth+1);
            }
            case 10 -> {
                for(int child;(child=in.readUnsignedByte())!=0;) {
                    in.skipNBytes(in.readUnsignedShort());
                    skip(in,child,depth+1);
                }
            }
            case 11 -> in.skipNBytes(4L*count(in));
            case 12 -> in.skipNBytes(8L*count(in));
            default -> throw new IOException("Unknown NBT tag "+type);
        }
    }
}
