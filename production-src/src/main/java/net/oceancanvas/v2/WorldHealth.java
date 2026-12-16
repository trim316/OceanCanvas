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
            if(current.cursor<81)current.tick(s.overworld());
        });
    }
    private int cursor=81,cx,cz,checked,skipped,issues,columns;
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
    String snapshot(CommandSourceStack src){
        storage(src);
        var t=ticket(src);
        int half=(NativeCanvas.geometry().maxXExclusive()+511)/512;
        StringBuilder map=new StringBuilder();
        for(int z=-half;z<half;z++)for(int x=-half;x<half;x++)
            map.append(heat.getOrDefault(new RegionJob.Region(x,z),'.'));
        String preview=t==null?"":t.ledger!=null?"Seals "+t.ledger.mismatches():
            "Fill "+t.structure.plan().changes().size()+" keep "+t.structure.plan().occupied();
        return String.join("|",map.toString(),safe?mode:"READ ONLY",free+" MB free",state,
            checked+" checked / "+skipped+" skip",issues+" flagged",first,
            seals<0?"Seals unchecked":"Missing seals "+seals,history.toString(),last,preview,t==null?"":t.token,
            columns+" columns",(NativeCanvas.admin(src)?"Admin ":"")+mode);
    }
    private void tick(ServerLevel w){
        int x=cx+cursor%9-4,z=cz+cursor/9-4;
        cursor++;
        try{
            var area=NativeCanvas.geometry();
            var c=w.getChunkSource().getChunkNow(x,z);
            if(c==null || !area.contains(x*16,z*16)||!area.contains(x*16+15,z*16+15)
                || NativeCanvas.session().restricted(x*16,z*16) || !c.getAllReferences().isEmpty()
                || !c.getBlockEntities().isEmpty()){
                skipped++;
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
            state="Scan "+cursor+"/81";
            if(cursor==81){
                state=checked==0?"No coverage":"Scan complete";
                if(checked>0){history.addLast(issues);if(history.size()>4)history.removeFirst();}
            }
        }catch(RuntimeException ex){cursor=81;state="Scan interrupted";}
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
    String request(CommandSourceStack src,String input){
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
                    +" checked="+checked+" skipped="+skipped+" columns="+columns+" flagged="+issues
                    +"\nRecent flagged counts "+history+" missingSeals="+seals+" last="+last
                    +"\nFirst 256 differences\n"+String.join("\n",details);
                Path path=Files.createTempFile(dir,"health-",".txt");
                Files.writeString(path,report);
                return "Saved oceancanvas-reports/"+path.getFileName();
            }
            if(!session.status().startsWith("COMPLETE"))return "Wait for a completed canvas";
            if(args[0].equals("scan")){
                if(cursor<81)return "Scan already running";
                if(src.getLevel()!=w)return "Visit the Overworld first";
                ledger(w);
                cx=src.getPlayer().getBlockX()>>4;cz=src.getPlayer().getBlockZ()>>4;
                heat.clear();details.clear();first="";cursor=checked=skipped=issues=columns=0;
                state="Scan queued";return "Checking loaded chunks near you";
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