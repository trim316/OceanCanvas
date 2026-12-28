package net.oceancanvas.v2;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import net.minecraft.world.level.ChunkPos;
import net.oceancanvas.v2.operation.CanvasCreationCheckpoint;
import net.oceancanvas.v2.operation.CanvasCreationCheckpoint.Spec;

/** A saved expansion owns only previously absent chunks outside its parent. */
final class Expansion {
    final CanvasGeometry area;
    final CanvasCreationCheckpoint receipt;
    final BitSet excluded;
    final int[] work;
    final int depth;
    private Expansion(CanvasGeometry area,CanvasCreationCheckpoint receipt,BitSet excluded,int[] work,int depth){
        this.area=area;this.receipt=receipt;this.excluded=excluded;this.work=work;this.depth=depth;
    }
    static int key(int x,int z){return (z+625)*1250+x+625;}
    static ChunkPos pos(int key){return new ChunkPos(key%1250-625,key/1250-625);}
    boolean excluded(int x,int z){
        return x>=-625&&x<625&&z>=-625&&z<625&&excluded.get(key(x,z));
    }
    static CanvasGeometry grow(CanvasGeometry a,String delta){
        var n=Arrays.stream(delta.trim().split("\\s+")).mapToInt(Integer::parseInt).toArray();
        if(n.length!=4||Arrays.stream(n).anyMatch(i->i<0||i>10000))throw new IllegalArgumentException();
        var b=new CanvasGeometry(a.minX()-n[0],a.minZ()-n[1],a.maxXExclusive()+n[2],a.maxZExclusive()+n[3]);
        if(b.radius()>10000||b.intersectingChunks()==a.intersectingChunks())throw new IllegalArgumentException();
        // A partially occupied edge chunk cannot be widened without editing saved terrain.
        if((n[0]>0 && b.minX()%16!=0)||(n[1]>0 && b.minZ()%16!=0)
            ||(n[2]>0 && b.maxXExclusive()%16!=0)||(n[3]>0 && b.maxZExclusive()%16!=0))throw new IllegalArgumentException();
        return b;
    }
    record Scan(BitSet fresh,int existing,int locked){}
    static Scan scan(Path dir,CanvasGeometry a,CanvasGeometry b,RegionProtection protection)throws IOException{
        Path root=dir.getParent().resolve("dimensions/minecraft/overworld");
        if(!Files.isDirectory(root.resolve("region")))throw new IOException("No Overworld region directory");
        return scanDimension(root,a,b,protection);
    }
    static Scan scanDimension(Path root,CanvasGeometry a,CanvasGeometry b,RegionProtection protection)throws IOException{
        var fresh=new BitSet();
        int existing=0,locked=0;
        for(int rz=b.minZ()>>9;rz<=(b.maxZExclusive()-1)>>9;rz++)
            for(int rx=b.minX()>>9;rx<=(b.maxXExclusive()-1)>>9;rx++){
                int x0=rx*32,z0=rz*32;
                if(a.contains(x0*16,z0*16)&&a.contains(x0*16+511,z0*16+511))continue;
                boolean protect=protection.locks().contains(new RegionJob.Region(rx,rz));
                var occupied=new BitSet(1024);
                for(String type:List.of("region","entities","poi")){
                    Path file=root.resolve(type).resolve("r."+rx+"."+rz+".mca");
                    if(Files.notExists(file)||Files.size(file)==0)continue;
                    if(Files.size(file)<8192)throw new IOException("Truncated region header");
                    try(var in=new DataInputStream(new BufferedInputStream(Files.newInputStream(file)))){
                        for(int i=0;i<1024;i++)if(in.readInt()!=0)occupied.set(i);
                    }
                }
                for(int i=0;i<1024;i++){
                    int x=x0+i%32,z=z0+i/32;
                    if(b.coverage(x,z)==CanvasGeometry.Coverage.OUTSIDE||a.coverage(x,z)!=CanvasGeometry.Coverage.OUTSIDE)continue;
                    if(protect||protection.precise().has(x,z))locked++;
                    else if(occupied.get(i))existing++;
                    else fresh.set(key(x,z));
                }
            }
        return new Scan(fresh,existing,locked);
    }
    static String bounds(CanvasGeometry a){
        return a.minX()+" "+a.minZ()+" "+a.maxXExclusive()+" "+a.maxZExclusive();
    }
    static void publish(Path target,byte[] bytes)throws IOException{
        var tmp=Files.createTempFile(target.getParent(),"expand-", ".tmp");
        try{
            Files.write(tmp,bytes);
            if(!Files.notExists(target))throw new IOException("Already scheduled");
            Files.move(tmp,target,StandardCopyOption.ATOMIC_MOVE);
        }finally{Files.deleteIfExists(tmp);}
    }
    // Use the creation scheduler's compact serpentine strips, skipping retained cells.
    static int[] ordered(BitSet mask,CanvasGeometry bounds)throws IOException{
        int left=bounds.minX()>>4,right=(bounds.maxXExclusive()-1)>>4;
        int top=bounds.minZ()>>4,bottom=(bounds.maxZExclusive()-1)>>4;
        int[] result=new int[mask.cardinality()];
        int next=0;
        for(int row=top;row<=bottom;row+=16){
            boolean reverse=((row-top)/16%2)!=0;
            for(int i=0;i<=right-left;i++){
                int x=reverse?right-i:left+i;
                for(int z=row;z<=Math.min(row+15,bottom);z++){
                    int k=key(x,z);
                    if(mask.get(k))result[next++]=k;
                }
            }
        }
        if(next!=result.length)throw new IOException("Expansion mask outside bounds");
        return result;
    }
    static Expansion open(Path dir,Spec base,CanvasCreationCheckpoint parent,RegionProtection protection)throws IOException{
        var area=base.geometry();
        var excluded=new BitSet();
        int depth=0;
        while(true){
            var folder=dir.resolve("expansion-"+(depth+1));
            var request=dir.resolve("expand-"+(depth+1)+".txt");
            if(Files.notExists(request)){
                if(!Files.notExists(folder))throw new IOException("Expansion request missing");
                return new Expansion(area,parent,excluded,null,depth);
            }
            parent.savedIdentity();
            var lines=Files.readAllLines(request);
            if(lines.size()!=2||!lines.getFirst().equals(parent.operationId().toString()))throw new IOException("Expansion parent mismatch");
            var target=grow(area,lines.getLast());
            var spec=new Spec(base.dimension(),base.seed(),base.minecraftVersion(),target,base.profile(),base.structuresEnabled(),base.rules());
            Files.createDirectories(folder);
            var mask=folder.resolve("targets.bin");
            if(Files.notExists(mask)){
                if(!Files.notExists(folder.resolve("creation.intent")))throw new IOException("Missing expansion mask");
                var scan=scan(dir,area,target,protection);
                if(Files.getFileStore(dir).getUsableSpace()<2_000_000_000L+scan.fresh.cardinality()*8192L)
                    throw new IOException("Expansion reserve");
                byte[] bytes=scan.fresh.toByteArray();
                publish(mask,bytes);
            }
            var bytes=Files.readAllBytes(mask);
            var stamp=folder.resolve("targets.id");
            var hash=UUID.nameUUIDFromBytes(bytes).toString();
            if(Files.notExists(stamp)&&Files.notExists(folder.resolve("creation.intent")))publish(stamp,hash.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            if(!hash.equals(Files.readString(stamp)))throw new IOException("Expansion mask changed");
            var fresh=BitSet.valueOf(bytes);
            for(int z=target.minZ()>>4;z<=(target.maxZExclusive()-1)>>4;z++)
                for(int x=target.minX()>>4;x<=(target.maxXExclusive()-1)>>4;x++)
                    if(area.coverage(x,z)==CanvasGeometry.Coverage.OUTSIDE&&!fresh.get(key(x,z)))excluded.set(key(x,z));
            parent=Files.notExists(folder.resolve("creation.intent"))?CanvasCreationCheckpoint.begin(folder,spec):CanvasCreationCheckpoint.resume(folder,spec);
            depth++;
            if(Files.notExists(folder.resolve("creation.saved"))){
                int[] work=ordered(fresh,target);
                for(int k:work){
                    var p=pos(k);
                    if(area.coverage(p.x(),p.z())!=CanvasGeometry.Coverage.OUTSIDE ||
                       target.coverage(p.x(),p.z())==CanvasGeometry.Coverage.OUTSIDE ||
                       protection.lockedChunk(p.x(),p.z()))throw new IOException("Invalid expansion target");
                }
                return new Expansion(target,parent,excluded,work,depth);
            }
            CanvasCreationCheckpoint.requireSaved(folder,spec);
            area=target;
        }
    }
}
