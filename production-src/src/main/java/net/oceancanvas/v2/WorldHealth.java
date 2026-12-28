package net.oceancanvas.v2;

import java.util.*;
import java.nio.file.*;
import java.time.Instant;
import java.io.IOException;
import net.fabricmc.fabric.api.event.lifecycle.v1.*;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap.Types;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.LevelResource;
import net.oceancanvas.mod.project.OceanCanvasDeepHealthService;

/** Server-thread only. Physical observations never grant permission to change blocks. */
final class WorldHealth {
    private static WorldHealth current=new WorldHealth();
    static WorldHealth get(){return current;}
    static void register(){
        ServerLifecycleEvents.SERVER_STOPPED.register(s->current=new WorldHealth());
        ServerTickEvents.END_SERVER_TICK.register(s->{
            if(current.stored!=null){current.tickStored(s.overworld());return;}
            int before=current.checked;
            for(int batch=0;batch<256 && current.cursor<current.limit && current.checked==before;batch++)
                current.tick(s.overworld());
        });
    }
    private int cursor,limit,cx,cz,checked,skipped,issues,columns;
    private int[] regions;
    private String scope="nearby";
    private int missing,protectedCount,occupied,edge;
    String selected(CommandSourceStack src,BitSet selected){
        if(!NativeCanvas.admin(src)||src.getPlayer()==null||!NativeCanvas.session().status().startsWith("COMPLETE"))
            return "Operator on completed world required";
        int side=2*((NativeCanvas.geometry().radius()+511)/512);
        if(selected.isEmpty()||selected.length()>side*side)return "Select regions first";
        return beginScan(src,"selection",selected.stream().toArray());
    }
    private String beginScan(CommandSourceStack src,String type,int[] targets){
        if(cursor<limit||Maintenance.ownsScan())return "Scan already running";
        if(src.getLevel()!=src.getServer().overworld())return "Visit the Overworld first";
        ledger(src.getServer().overworld());
        cx=src.getPlayer().getBlockX()>>4;cz=src.getPlayer().getBlockZ()>>4;
        scope=type;regions=targets;
        limit=regions!=null?regions.length*1024:type.equals("chunk")?1:81;
        heat.clear();details.clear();first="";cursor=checked=skipped=issues=columns=0;
        missing=protectedCount=occupied=edge=0;
        state="Scan queued";return "Checking loaded chunks: "+scope;
    }
    boolean scanning(){return cursor<limit;}
    String outcome(){return state+" checked="+checked+" skipped="+skipped+" issues="+issues;}
    String surveyReport(){
        return state+" checked="+checked+" skipped="+skipped+" issues="+issues+" missing="+missing
            +" columns="+columns+" protected="+protectedCount+" edge="+edge+" occupied="+occupied
            +(first.isBlank()?"":" first="+first);
    }
    void schedule(){
        int side=2*((NativeCanvas.geometry().radius()+511)/512);
        regions=java.util.stream.IntStream.range(0,side*side).toArray();
        scope="scheduled";limit=regions.length*1024;
        heat.clear();details.clear();first="";cursor=checked=skipped=issues=columns=0;
        missing=protectedCount=occupied=edge=0;state="Scan queued";
    }
    private String state="No scan",first="",last="No action",mode="Unknown";
    private long seals=-1,free=-1,lastExport;
    private boolean safe;
    private final Deque<Integer> history=new ArrayDeque<>();
    private final Map<RegionJob.Region,Character> heat=new HashMap<>();
    private final List<String> details=new ArrayList<>();
    private record Ticket(String owner,String token,long deadline,UUID revision,
                          OceanCanvasDeepHealthService.Report ledger,StructureRepair.Preview structure){}
    private Ticket pending;

    boolean writable(){return safe;}
    boolean writable(CommandSourceStack src){storage(src);return safe;}
    private void storage(CommandSourceStack src){
        var session=NativeCanvas.session();
        safe=false;
        try{
            free=Files.getFileStore(src.getServer().getWorldPath(LevelResource.ROOT)).getUsableSpace()/1_000_000;
            if(!session.storageHealthy()||free<2000){mode="Storage alert";return;}
            if(!session.status().startsWith("COMPLETE")){
                safe=!session.status().startsWith("FAILED");
                mode=safe?"Job active":"Job failed";return;
            }
            session.completedIdentity();
            mode="Receipt OK";safe=true;
        }catch(Exception ex){mode="Check save files";}
    }
    private Ticket ticket(CommandSourceStack src){
        return pending!=null && src.getPlayer()!=null && pending.owner.equals(src.getPlayer().getStringUUID())
            && pending.deadline>System.nanoTime() && pending.revision.equals(NativeCanvas.session().protection.revision())
            && NativeCanvas.admin(src) && safe ?pending:null;
    }
    private long sampledAt,gcMillis;
    private int completed;
    private final Deque<Double> rates=new ArrayDeque<>();
    private String pace="Collecting samples";
    String telemetry(CommandSourceStack src){
        var rt=Runtime.getRuntime();
        String[] status=NativeCanvas.session().status().split(" ");
        String[] parts=status[1].split("/");
        int now=Integer.parseInt(parts[0]),total=Integer.parseInt(parts[1]);
        long stamp=System.nanoTime();
        long gc=java.lang.management.ManagementFactory.getGarbageCollectorMXBeans().stream()
            .mapToLong(b->Math.max(0,b.getCollectionTime())).sum();
        if(sampledAt==0||stamp-sampledAt>=2_000_000_000L){
            if(sampledAt!=0&&status[0].equals("RUNNING")&&now>=completed){
                rates.addLast((now-completed)*1e9/(stamp-sampledAt));
                if(rates.size()>12)rates.removeFirst();
                pace=GenerationForecast.describe(rates,total-now)+String.format(Locale.ROOT,
                    "   %.1f chunks/s   GC +%d ms",rates.stream().mapToDouble(v->v).average().orElse(0),gc-gcMillis);
            }else{
                rates.clear();
                pace=status[0].equals("RUNNING")?"Collecting samples":status[0];
            }
            gcMillis=gc;sampledAt=stamp;completed=now;
        }
        int workers=net.minecraft.util.Util.maxAllowedExecutorThreads();
        return String.format(Locale.ROOT,"BG %d   %.1f MSPT   heap %d%%   %s",workers,src.getServer().getAverageTickTimeNanos()/1e6,
            100*(rt.totalMemory()-rt.freeMemory())/rt.maxMemory(),pace);
    }
    String snapshot(CommandSourceStack src){
        storage(src);
        var t=ticket(src);
        int half=(NativeCanvas.geometry().radius()+511)/512;
        StringBuilder map=new StringBuilder();
        for(int z=-half;z<half;z++)for(int x=-half;x<half;x++)
            map.append(heat.getOrDefault(new RegionJob.Region(x,z),'.'));
        String preview=t==null?"":t.ledger!=null?"Seals "+t.ledger.mismatches():
            "Fill "+t.structure.plan().changes().size()+" keep "+t.structure.plan().occupied();
        return String.join("|",map.toString(),safe?mode:"READ ONLY",free+" MB free",state,
            checked+" checked / "+skipped+" skip",issues+" flagged",first,
            seals<0?"Seals unchecked":"Missing seals "+seals,history.toString(),last,preview,t==null?"":t.token,
            columns+" columns",(NativeCanvas.admin(src)?"Admin ":"")+mode,telemetry(src),Expansion.bounds(NativeCanvas.geometry()));
    }
    private void tick(ServerLevel w){
        int x=cx,z=cz;
        if(regions!=null){
            int side=2*((NativeCanvas.geometry().radius()+511)/512);
            int index=regions[cursor/1024];
            x=(index%side-side/2)*32+cursor%32;
            z=(index/side-side/2)*32+cursor%1024/32;
        }else if(limit==81){x+=cursor%9-4;z+=cursor/9-4;}
        cursor++;
        try{
            var area=NativeCanvas.geometry();
            var c=w.getChunkSource().getChunkNow(x,z);
            if(c==null || !area.contains(x*16,z*16)||!area.contains(x*16+15,z*16+15)
                || NativeCanvas.session().restricted(x*16,z*16) || !c.getAllReferences().isEmpty()
                || !c.getBlockEntities().isEmpty()){
                skipped++;
                if(!area.contains(x*16,z*16)||!area.contains(x*16+15,z*16+15))edge++;
                else if(NativeCanvas.session().restricted(x*16,z*16))protectedCount++;
                else if(c==null)missing++;
                else occupied++;
            }else{
                var region=new RegionJob.Region(x>>5,z>>5);
                checked++;
                heat.putIfAbsent(region,'G');
                var pos=new BlockPos.MutableBlockPos();
                for(int bx=x*16;bx<x*16+16;bx++)for(int bz=z*16;bz<z*16+16;bz++){
                    columns++;
                    String fault=null;
                    if(!c.getBlockState(pos.set(bx,40,bz)).is(Blocks.SAND))fault="Floor";
                    else if(!c.getBlockState(pos.set(bx,-64,bz)).is(Blocks.BEDROCK))fault="Base";
                    else if(!w.getBiome(pos.set(bx,48,bz)).is(Biomes.OCEAN))fault="Biome";
                    else if(c.getHeight(Types.OCEAN_FLOOR,bx&15,bz&15)!=40 ||
                            c.getHeight(Types.WORLD_SURFACE,bx&15,bz&15)!=62)fault="Height";
                    else if(w.getBrightness(LightLayer.SKY,pos.set(bx,63,bz))!=15)fault="Sky";
                    else for(int y=41;y<=62;y++){
                        var fluid=c.getFluidState(pos.set(bx,y,bz));
                        if(!fluid.is(Fluids.WATER)||!fluid.isSource()){fault="Water "+y;break;}
                    }
                    if(fault!=null){
                        heat.put(region,'R');
                        String line=fault+" XZ "+bx+" "+bz;
                        if(issues++==0)first=line;
                        if(details.size()<256)details.add(line);
                    }
                }
            }
            state="Scan "+cursor+"/"+limit;
            if(cursor==limit){
                state=checked==0?"No coverage":"Scan complete";
                if(checked>0){history.addLast(issues);if(history.size()>4)history.removeFirst();}
            }
        }catch(RuntimeException ex){cursor=limit;state="Scan interrupted";}
    }

    private OceanCanvasDeepHealthService.Report ledger(ServerLevel w){
        var r=OceanCanvasDeepHealthService.scan(w,256);
        seals=r.mismatches();
        return r;
    }
    private void allowLedger(OceanCanvasDeepHealthService.Report r)throws IOException{
        if(r.truncated() || r.mismatches()>256 ||
            r.findings().stream().filter(f->f.repairable()).count()!=r.mismatches())
            throw new IOException("Incomplete preview");
        for(var f:r.findings())if(f.repairable()){
            int x=Math.multiplyExact(f.chunkX(),16),z=Math.multiplyExact(f.chunkZ(),16);
            if(!NativeCanvas.geometry().contains(x,z)||!NativeCanvas.geometry().contains(x+15,z+15)
                || NativeCanvas.session().restricted(x,z))throw new IOException("Restricted");
        }
    }
    private StoredHealth stored,survey;
    private CanvasGeometry bounds;

    String beginStored(CommandSourceStack src,boolean deep,BitSet selection){
        if(!NativeCanvas.admin(src))return "Operator required";
        if(scanning()||Maintenance.ownsScan())return "Scan already running";
        if(src.getLevel()!=src.getServer().overworld() ||
            !NativeCanvas.session().status().startsWith("COMPLETE"))return "Completed Overworld required";
        bounds=NativeCanvas.geometry();
        var surveyPlan=new StoredHealth(bounds,deep,selection);
        if(surveyPlan.total==0)return "Selection outside canvas";
        survey=stored=surveyPlan;
        scope=selection!=null?"deep-selection":deep?"deep":"stored";regions=null;limit=stored.total;cx=cz=0;
        heat.clear();details.clear();first="";cursor=checked=skipped=issues=columns=0;
        missing=protectedCount=occupied=edge=0;
        state="Stored scan queued";
        return state;
    }

    private int persisted;
    void resumeScheduled(Path path,String key){
        persisted=0;
        SurveyCheckpoint saved;
        try{saved=SurveyCheckpoint.read(path,key,limit);}
        catch(IOException ex){
            org.slf4j.LoggerFactory.getLogger("OceanCanvas").warn("Unreadable survey checkpoint. Starting a full scan.",ex);
            return;
        }
        if(saved==null)return;
        stored.resume(saved);
        int width=((bounds.maxXExclusive()-1)>>4)-(bounds.minX()>>4)+1;
        for(byte code:saved.codes()){
            int x=(bounds.minX()>>4)+cursor%width,z=(bounds.minZ()>>4)+cursor/width;
            cursor++;
            switch(code){
                case 3 -> {edge++;skipped++;}
                case 4 -> {protectedCount++;skipped++;}
                case 5 -> {occupied++;skipped++;}
                default -> {
                    checked++;
                    var r=new RegionJob.Region(x>>5,z>>5);
                    if(code==2){columns+=256;heat.putIfAbsent(r,'G');}
                    else{if(code==6)missing++;issues++;heat.put(r,'R');}
                }
            }
        }
        details.addAll(saved.findings());
        if(!details.isEmpty())first=details.getFirst();
        persisted=cursor;state="Stored "+cursor+"/"+limit;
        org.slf4j.LoggerFactory.getLogger("OceanCanvas").info("OC survey resumed {}/{}",cursor,limit);
    }
    void checkpointScheduled(Path path,String key)throws IOException{
        if(stored==null||cursor==0||cursor==limit||persisted>0&&cursor-persisted<8192)return;
        stored.checkpoint(cursor,details).write(path,key);
        persisted=cursor;
        org.slf4j.LoggerFactory.getLogger("OceanCanvas").info("OC survey checkpoint {}/{}",cursor,limit);
    }

    private void tickStored(ServerLevel world){
        if(!bounds.equals(NativeCanvas.geometry()) || !NativeCanvas.session().status().startsWith("COMPLETE")){
            stored=null;cursor=limit;state="Stored scan interrupted";return;
        }
        try{
            stored.fill(world);
            long started=System.nanoTime();
            while(System.nanoTime()-started<5_000_000L){
                var read=stored.poll();
                if(read==null)break;
                int x=read.x(),z=read.z();
                cursor++;
                var region=new RegionJob.Region(x>>5,z>>5);
                String fault;
                try{
                    var tag=read.future().join();
                    boolean border=!bounds.contains(x*16,z*16)||!bounds.contains(x*16+15,z*16+15);
                    if(tag.isEmpty()){missing++;fault="Missing";}
                    else fault=stored.inspect(tag.get(),x,z,!border&&!NativeCanvas.session().restricted(x*16,z*16));
                    if("Restricted".equals(fault)){
                        stored.mark(x,z,border?"Boundary":"Protected or restored");
                        if(border)edge++;else protectedCount++;
                        skipped++;continue;
                    }
                    if("Occupied".equals(fault)){stored.mark(x,z,fault);occupied++;skipped++;continue;}
                }catch(RuntimeException ex){fault="Read or format error";}
                checked++;
                stored.mark(x,z,fault);
                if(fault==null){columns+=stored.deep?256:4;heat.putIfAbsent(region,'G');}
                else{
                    heat.put(region,'R');
                    String line=fault+" chunk "+x+" "+z;
                    if(issues++==0)first=line;
                    if(details.size()<256)details.add(line);
                }
            }
            state="Stored "+cursor+"/"+limit;
            if(cursor==limit){
                stored=null;state=checked==0?"No coverage":"Stored complete";
                if(checked>0){history.addLast(issues);if(history.size()>4)history.removeFirst();}
                org.slf4j.LoggerFactory.getLogger("OceanCanvas").info("OC stored health {} columns={} missing={} first={}",outcome(),columns,missing,first);
            }
        }catch(RuntimeException ex){stored=null;cursor=limit;state="Stored scan interrupted";}
    }

    String request(CommandSourceStack src,String input){
        if(NativeCanvas.admin(src)){
            if(input.trim().equals("scan stored"))return beginStored(src,false,null);
            if(input.trim().equals("scan deep"))return beginStored(src,true,null);
            if(input.trim().startsWith("result ")){
                String[] parts=input.trim().split(" +");
                if(survey==null)return "No stored survey this session";
                if(parts.length==3)try{
                    int x=Integer.parseInt(parts[1]),z=Integer.parseInt(parts[2]);
                    return "Last stored survey chunk "+x+" "+z+" - "+survey.describe(x,z);
                }catch(NumberFormatException ignored){}
                return "Use result chunkX chunkZ";
            }
            if(input.trim().equals("status"))return outcome()+" "+first;
            if(input.trim().equals("scan cancel")&&stored!=null){
                if(Maintenance.ownsScan())return "Scheduled scan active";
                stored=null;cursor=limit;state="Stored scan cancelled";return state;
            }
        }
        if(!NativeCanvas.admin(src)||src.getPlayer()==null)return "Operator player required";
        storage(src);
        var w=src.getServer().overworld();
        var session=NativeCanvas.session();
        String[] args=input.trim().split("[ ,]+");
        try{
            if(args[0].equals("export")){
                if(lastExport!=0 && System.nanoTime()-lastExport<10_000_000_000L)return "Wait ten seconds between exports";
                lastExport=System.nanoTime();
                Path dir=src.getServer().getServerDirectory().resolve("oceancanvas-reports");
                Files.createDirectories(dir);
                if(Files.isSymbolicLink(dir))return "Report directory refused";
                String report="OceanCanvas "+net.oceancanvas.mod.OceanCanvas.VERSION+" "+Instant.now()
                    +"\n"+session.status()+"\n"+mode+" freeMB="+free+"\n"+state+" centerChunk="+cx+","+cz
                    +" scope="+scope+" unloaded="+missing+" restricted="+protectedCount+" boundary="+edge+" occupied="+occupied
                    +" checked="+checked+" skipped="+skipped+" columns="+columns+" flagged="+issues
                    +"\nRecent flagged counts "+history+" missingSeals="+seals+" last="+last
                    +"\nFirst 256 differences\n"+String.join("\n",details);
                Path path=Files.createTempFile(dir,"health-",".txt");
                Files.writeString(path,report);
                return "Saved oceancanvas-reports/"+path.getFileName();
            }
            if(!session.status().startsWith("COMPLETE"))return "Wait for a completed canvas";
            if(args[0].equals("scan")){
                String target=args.length>1?args[1]:"nearby";
                if(target.equals("all")){
                    int side=2*((NativeCanvas.geometry().radius()+511)/512);
                    return beginScan(src,"all",java.util.stream.IntStream.range(0,side*side).toArray());
                }
                if(target.equals("cancel")&&Maintenance.ownsScan())return "Scheduled scan active";
                if(target.equals("cancel")){cursor=limit;state="Scan cancelled";return state;}
                if(!Set.of("chunk","nearby").contains(target))return "Use scan nearby, chunk, all or cancel";
                return beginScan(src,target,null);
            }
            if(!safe)return "Read only. Check storage and region records";
            session.completedIdentity();
            if(args[0].equals("confirm")){
                var t=ticket(src);
                if(t==null||args.length!=2||!t.token.equals(args[1]))return "Preview expired or changed";
                pending=null;
                if(t.ledger!=null){
                    var now=ledger(w);
                    if(!now.equals(t.ledger))return last="Ledger changed";
                    allowLedger(now);
                    int repaired=OceanCanvasDeepHealthService.repairMetadata(w).repaired();
                    if(!src.getServer().saveEverything(true,true,true)||!session.storageHealthy())
                        return last="Check save now";
                    ledger(w);
                    return last="Seals fixed "+repaired;
                }
                int n=session.repair.confirm(src,t.structure.token());
                return last=n>0?"Blocks fixed "+n:"Repair refused";
            }
            pending=null;
            OceanCanvasDeepHealthService.Report r=null;
            StructureRepair.Preview p=null;
            if(args[0].equals("seals")){
                r=ledger(w);
                if(seals==0)return last="No missing seals";
                allowLedger(r);
            }else if(args[0].equals("structure") && args.length==4){
                int x=Integer.parseInt(args[1]),y=Integer.parseInt(args[2]),z=Integer.parseInt(args[3]);
                if(y< -64||y>319)return "Invalid height";
                if(session.repair.preview(src,new BlockPos(x,y,z))==0)return last="Preview refused";
                p=session.repair.previewFor(src);
                if(p==null)return last="No gaps found";
            }else return "Enter block X Y Z";
            pending=new Ticket(src.getPlayer().getStringUUID(),UUID.randomUUID().toString(),
                System.nanoTime()+120_000_000_000L,session.protection.revision(),r,p);
            return last="Review preview";
        }catch(Exception ex){return last="Check failed";}
    }
}