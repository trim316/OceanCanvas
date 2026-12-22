package net.oceancanvas.v2;

import java.io.*;
import java.nio.file.*;
import java.nio.channels.FileChannel;
import java.security.MessageDigest;
import java.util.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.level.*;
import static java.nio.charset.StandardCharsets.UTF_8;

/** Dimension-owned state. Geometry changes only before level construction. */
final class StudioCanvas {
    private static final TicketType LOAD=new TicketType(TicketType.NO_TIMEOUT,TicketType.FLAG_LOADING);
    private final Path dir,file,regions;
    final String id,path,label;
    private boolean matches(ServerLevel level){return id.equals(level.dimension().identifier().toString());}
    private final CanvasGeometry initial;
    CanvasGeometry area;
    final BitSet exclusions=new BitSet();
    final RegionProtection protection;
    private volatile Set<RegionJob.Region> locks;
    private final Map<ChunkPos,Long> pending=new LinkedHashMap<>();
    private String phase="IDLE",delta="-";
    private int cursor,saved,limit=16;
    private long last,sampleStart,activeNanos;
    private int admitted;
    // Advisory timing is separate from the generation checkpoint and never controls admission.
    private int measuredRate(){
        Path path=dir.resolve("rate-v1");
        try{
            if(!Files.isRegularFile(path,LinkOption.NOFOLLOW_LINKS)||Files.size(path)>256)return 0;
            String[] parts=Files.readString(path).split(" ");
            if(parts.length!=3||!parts[0].equals(id))return 0;
            return rate(Integer.parseInt(parts[1]),Long.parseLong(parts[2]));
        }catch(IOException|NumberFormatException ignored){return 0;}
    }
    static int rate(int chunks,long nanos){
        if(chunks<32||chunks>1562500||nanos<100_000_000L)return 0;
        return Math.max(1,(int)(chunks*1_000_000_000L/nanos));
    }
    private void recordRate(){
        if(rate(admitted,activeNanos)>0)try{
            Path tmp=Files.createTempFile(dir,"rate-",".tmp");
            try{
                Files.writeString(tmp,id+" "+admitted+" "+activeNanos);
                Files.move(tmp,dir.resolve("rate-v1"),StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);
            }finally{Files.deleteIfExists(tmp);}
        }catch(IOException e){
            org.slf4j.LoggerFactory.getLogger("OceanCanvas").warn("Could not persist expansion estimate",e);
        }
        sampleStart=0;activeNanos=0;admitted=0;
    }
    private boolean pause;
    private record Check(int attempts,java.util.concurrent.CompletableFuture<?> barrier){}
    private final Map<ChunkPos,Check> checks=new HashMap<>();
    private int radius(ChunkPos pos){
        for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=1;dz++){
            int x=pos.x()+dx,z=pos.z()+dz;
            if(excluded(x,z)||area.coverage(x,z)==CanvasGeometry.Coverage.OUTSIDE)return 1;
        }
        return 0;
    }
    private boolean lit(ServerLevel level,net.minecraft.world.level.chunk.LevelChunk chunk){
        var pos=chunk.getPos();
        if(NativeCanvas.usesNativeTerrain(level,pos))return true;
        if(radius(pos)>0)for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=1;dz++)
            if(level.getChunkSource().getChunkNow(pos.x()+dx,pos.z()+dz)==null)return false;
        var prior=checks.get(pos);
        if(prior!=null){
            if(!prior.barrier.isDone())return false;
            prior.barrier.join();
        }
        var engine=level.getChunkSource().getLightEngine();
        var sky=engine.getLayerListener(LightLayer.SKY);
        var cursor=new net.minecraft.core.BlockPos.MutableBlockPos();
        int updates=0;
        for(int x=pos.getMinBlockX();x<=pos.getMaxBlockX();x++)
            for(int z=pos.getMinBlockZ();z<=pos.getMaxBlockZ();z++){
                if(!area.contains(x,z)||chunk.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE,x&15,z&15)!=62)continue;
                for(int y=62;y>40;y--){
                    cursor.set(x,y,z);
                    if(!chunk.getBlockState(cursor).getFluidState().is(net.minecraft.tags.FluidTags.WATER))break;
                    int direct=Math.max(0,y-48),light=sky.getLightValue(cursor);
                    if(light==direct)continue;
                    if(prior!=null&&light>direct){
                        boolean supported=false;
                        for(var direction:net.minecraft.core.Direction.values())
                            if(sky.getLightValue(cursor.relative(direction))>light){supported=true;break;}
                        if(supported)continue;
                    }
                    if(prior!=null&&prior.attempts>=5)throw new IllegalStateException("Unsettled Studio sky "+cursor);
                    for(var d:net.minecraft.core.Direction.Plane.HORIZONTAL){
                        var neighbor=cursor.relative(d);
                        if(!area.contains(neighbor.getX(),neighbor.getZ()))engine.checkBlock(neighbor);
                    }
                    engine.checkBlock(cursor.immutable());
                    updates++;
                }
            }
        if(updates==0){
            if(checks.remove(pos)!=null)chunk.markUnsaved();
            return true;
        }
        checks.put(pos,new Check(prior==null?1:prior.attempts+1,engine.waitForPendingTasks(pos.x(),pos.z())));
        return false;
    }
    private String problem="";
    private String signature="";
    private int[] order;
    StudioCanvas(Path world,CanvasGeometry initial,String name)throws Exception{
        if(!name.matches("studio|canvas_[a-z][a-z0-9_]{0,31}"))throw new IOException("Unsafe dimension");
        id="oceancanvas:"+name;
        path="dimensions/oceancanvas/"+name;
        label=name.equals("studio")?"Studio":name;
        this.initial=area=initial;
        dir=world.resolve("oceancanvas-native").resolve(name);
        file=dir.resolve("state-v1");
        regions=world.resolve(path);
        protection=new RegionProtection(dir);
        locks=Set.copyOf(protection.locks());
        if(!Files.notExists(file)){
            String text=Files.readString(file);
            String[] lines=text.split("\n",-1);
            if(lines.length!=7||!hash(text.substring(0,text.lastIndexOf('\n'))).equals(lines[6])
                ||!lines[0].equals(Expansion.bounds(initial)))throw new IOException("Invalid Studio checkpoint");
            signature=hash(text);
            int[] b=Arrays.stream(lines[1].split(" ")).mapToInt(Integer::parseInt).toArray();
            area=new CanvasGeometry(b[0],b[1],b[2],b[3]);
            exclusions.or(BitSet.valueOf(Base64.getDecoder().decode(lines[2])));
            phase=lines[3];saved=cursor=Integer.parseInt(lines[4]);delta=lines[5];
            if(!Set.of("RUNNING","PAUSED","COMPLETE","IDLE","EXPAND").contains(phase)
                ||area.radius()>10000||cursor<0||cursor>area.intersectingChunks())throw new IOException("Bad Studio state");
            if(phase.equals("EXPAND")){
                var target=Expansion.grow(area,delta);
                var scan=Expansion.scanDimension(regions,area,target,protection);
                reserve(scan.fresh().cardinality());
                for(int z=target.minZ()>>4;z<=(target.maxZExclusive()-1)>>4;z++)
                    for(int x=target.minX()>>4;x<=(target.maxXExclusive()-1)>>4;x++)
                        if(area.coverage(x,z)==CanvasGeometry.Coverage.OUTSIDE&&!scan.fresh().get(Expansion.key(x,z)))
                            exclusions.set(Expansion.key(x,z));
                area=target;delta="-";cursor=saved=0;phase="RUNNING";
                persist();
            }
        }
    }
    static String hash(String s)throws Exception{
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(s.getBytes(UTF_8)));
    }
    private void reserve(long cells)throws IOException{
        if(Files.getFileStore(dir.getParent()).getUsableSpace()<2_000_000_000L+cells*8192L)
            throw new IOException("Insufficient Studio save space");
    }
    private void persist()throws Exception{
        Files.createDirectories(dir);
        String body=String.join("\n",Expansion.bounds(initial),Expansion.bounds(area),
            Base64.getEncoder().encodeToString(exclusions.toByteArray()),phase,Integer.toString(saved),delta);
        String text=body+"\n"+hash(body);
        Path tmp=Files.createTempFile(dir,"state-",".tmp");
        try{
            Files.writeString(tmp,text);
            try(var channel=FileChannel.open(tmp,StandardOpenOption.WRITE)){channel.force(true);}
            Files.move(tmp,file,StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);
            signature=hash(text);
            if(File.separatorChar=='/')try(var channel=FileChannel.open(dir,StandardOpenOption.READ)){channel.force(true);}
        }finally{Files.deleteIfExists(tmp);}
    }
    boolean excluded(int x,int z){
        return x>=-625&&x<625&&z>=-625&&z<625&&exclusions.get(Expansion.key(x,z));
    }
    boolean restricted(int x,int z){
        return excluded(x,z)||locks.contains(new RegionJob.Region(x>>5,z>>5));
    }
    String identity()throws Exception{
        if(!problem.isEmpty()||!pending.isEmpty()||!Set.of("IDLE","COMPLETE").contains(phase))
            throw new IOException("Studio must be idle");
        if(!signature.equals(Files.notExists(file)?"":hash(Files.readString(file)))||!protection.intact())
            throw new IOException("Studio state changed. Restart");
        return id+" "+Expansion.bounds(area)+" "+signature+" "+protection.revision();
    }
    String status(){
        return label+" "+phase+" "+cursor+"/"+area.intersectingChunks()+" queued="+pending.size()+
            " bounds="+Expansion.bounds(area)+" retained="+exclusions.cardinality()+" locks="+locks.size()+" "+problem;
    }
    ServerLevel level(MinecraftServer s)throws IOException{
        for(var level:s.getAllLevels())if(matches(level)){
            if(level.getMinY()!=NativeCanvas.PLAN.minY()||level.getMaxY()+1!=NativeCanvas.PLAN.maxYExclusive())
                throw new IOException("Unsupported Studio height");
            return level;
        }
        throw new IOException("Install the Studio data pack and restart");
    }
    record Forecast(String details,String token,String summary){}
    Forecast forecast(MinecraftServer server,String args)throws Exception{
        level(server);
        String key=identity();
        var target=Expansion.grow(area,args);
        if(!server.saveEverything(true,true,true)||!NativeCanvas.session().storageHealthy())
            throw new IOException("Flush refused");
        var scan=Expansion.scanDimension(regions,area,target,protection);
        int count=scan.fresh().cardinality();
        reserve(count);
        String details="expand "+args+" fresh="+count+" retained="+scan.existing()+" protected="+scan.locked();
        long free=Files.getFileStore(dir.getParent()).getUsableSpace();
        int speed=measuredRate();
        if(speed>0)details+=" rate="+speed+" chunks/s estimate="+((count+speed-1)/speed)+"s";
        String summary=count+" "+scan.existing()+" "+scan.locked()+" "+area.intersectingChunks()+" "+free+" "+speed;
        return new Forecast(details,hash(key+details).substring(0,32),summary);
    }
    String command(MinecraftServer server,String[] a)throws Exception{
        level(server);
        if(a.length<2||a[1].equals("status"))return status();
        if(!NativeCanvas.session().storageHealthy())throw new IOException("Storage error");
        if(a[1].equals("pause")&&phase.equals("RUNNING")){
            pause=true;return label+" draining";
        }
        if(a[1].equals("resume")&&phase.equals("PAUSED")&&problem.isEmpty()){
            phase="RUNNING";pause=false;persist();return status();
        }
        String id=identity();
        if(Set.of("policy","explain","zone").contains(a[1])){
            try{return protection.regionCommand(area,Arrays.copyOfRange(a,1,a.length));}
            finally{locks=Set.copyOf(protection.locks());}
        }
        if(a[1].equals("locks"))return label+" regions "+locks;
        int size=switch(a[1]){
            case "protect","unlock" -> 4;
            case "expand" -> 6;
            case "pregen" -> 2;
            default -> throw new IOException("studio status|locks|protect|unlock|expand|pregen|pause|resume|recover");
        };
        if(a.length!=size&&a.length!=size+1)throw new IOException("Invalid Studio arguments");
        String args=String.join(" ",Arrays.copyOfRange(a,2,size));
        String info=a[1]+" "+args;
        RegionJob.Region region=null;
        if(size==4){
            region=RegionJob.Region.parse(args);
            if(!RegionProtection.intersects(area,region))throw new IOException("Outside Studio");
        }
        if(size==6)info=forecast(server,args).details();
        if(size==2)reserve(area.intersectingChunks());
        String token=hash(id+info).substring(0,32);
        if(a.length==size)return label+" "+info+". Confirm "+token;
        if(!a[size].equals(token))throw new IOException("Stale Studio preview");
        Files.createDirectories(dir);
        if(region!=null){
            protection.update(area,region,protection.revision(),a[1].equals("protect"));
            locks=Set.copyOf(protection.locks());
            return status();
        }
        if(size==6){phase="EXPAND";delta=args;persist();return label+" expansion scheduled. Restart server";}
        phase="RUNNING";saved=cursor=0;pause=false;persist();return status();
    }
    boolean running(){return phase.equals("RUNNING");}
    // All dimensions retain dirty chunks on the same heap. Leave headroom for
    // vanilla neighbors, pending lighting and the server-wide save itself.
    static int checkpointInterval(int running){
        return running<=1?16384:Math.max(1,8192/running);
    }
    void tick(MinecraftServer s,boolean healthy,int running){
        if(!phase.equals("RUNNING"))return;
        try{
            var level=level(s);
            var source=level.getChunkSource();
            if(!healthy)throw new IOException("Storage failure");
            if(sampleStart==0)sampleStart=System.nanoTime();
            if(order==null){
                var mask=new BitSet();
                for(int z=area.minZ()>>4;z<=(area.maxZExclusive()-1)>>4;z++)
                    for(int x=area.minX()>>4;x<=(area.maxXExclusive()-1)>>4;x++)mask.set(Expansion.key(x,z));
                order=Expansion.ordered(mask,area);
            }
            long now=System.nanoTime();
            if(last!=0&&now-last>120_000_000L)limit=Math.max(2,limit/2);
            else if(limit<192)limit++;
            if(running>1)limit=Math.min(limit,Math.max(1,192/running));
            last=now;
            for(var it=pending.entrySet().iterator();it.hasNext();){
                var item=it.next();
                var pos=item.getKey();
                var chunk=source.getChunkNow(pos.x(),pos.z());
                if(chunk!=null&&chunk.isLightCorrect()&&lit(level,chunk)){
                    source.removeTicketWithRadius(LOAD,pos,radius(pos));
                    it.remove();
                }else if(now-item.getValue()>180_000_000_000L)throw new IOException("Studio stalled "+pos);
            }
            if(pause||cursor==order.length||cursor-saved>=checkpointInterval(running)){
                if(!pending.isEmpty())return;
                if(!s.saveEverything(true,true,true)||!NativeCanvas.session().storageHealthy())throw new IOException("Studio save refused");
                saved=cursor;
                phase=cursor==order.length?"COMPLETE":pause?"PAUSED":"RUNNING";
                persist();
                org.slf4j.LoggerFactory.getLogger("OceanCanvas").info(status());
                if(!phase.equals("RUNNING")){
                    activeNanos+=System.nanoTime()-sampleStart;
                    sampleStart=0;
                    if(phase.equals("COMPLETE"))recordRate();
                    order=null;return;
                }
                reserve(order.length-cursor);
            }
            for(int budget=128;budget-->0&&pending.size()<limit&&cursor<order.length;){
                var pos=Expansion.pos(order[cursor++]);
                if(restricted(pos.x(),pos.z()))continue;
                source.addTicketWithRadius(LOAD,pos,radius(pos));
                pending.put(pos,now);
                admitted++;
            }
        }catch(Exception failure){
            phase="FAILED";problem=failure.toString();
            for(var level:s.getAllLevels())if(matches(level))
                for(var p:pending.keySet())level.getChunkSource().removeTicketWithRadius(LOAD,p,radius(p));
            pending.clear();
            org.slf4j.LoggerFactory.getLogger("OceanCanvas").error("Studio stopped. Restart to retry",failure);
        }
    }
}
