package test;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap.Types;
import net.oceancanvas.mod.project.*;
import net.oceancanvas.mod.project.OceanCanvasPlanLibraryData.*;
import static net.oceancanvas.mod.project.OceanCanvasDeploymentService.*;
import java.nio.file.*;
import java.util.*;
import java.security.MessageDigest;

public class ProjectAudit implements ModInitializer {
    static final Path lab=Path.of("D:/OCGate55");
    static final String id="probe", actor="lab", job="4e0373cb-c0f3-4060-98ce-c0e8aa370366";
    static void check(boolean ok,Object msg){if(!ok)throw new IllegalStateException(msg.toString());}
    static void log(Object x){System.out.println("OCQA "+x);}
    static String hash(String path)throws Exception{
        String h=HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(lab.resolve(path))));
        log(path+" "+h);
        return h;
    }
    static void prepare(ServerLevel w)throws Exception{
        var d=OceanCanvasForeverWorldStewardshipData.get(w);
        d.setRole("BACKUP",job);
        var block=OceanCanvasForeverWorldStewardship.blockRect(w,"DEPLOYMENT",16,23,24,31,"","","");
        log(block);
        check(!block.isBlank(),"backup writable");
        d.setRole("STAGING",job);
        var reserve=d.addReserve("Probe",16,23,24,31,"26.2","QA");
        block=OceanCanvasForeverWorldStewardship.blockRect(w,"DEPLOYMENT",16,23,24,31,"","","");
        log(block);
        check(!block.isBlank() && d.removeReserve(reserve.id()),"reserve");
        var r=d.startRehearsal("26.2","26.2","61e9a841976e71d69326b6a877200d71460f445f9103a88d21b90b89000f7f0e",
            OceanCanvasForeverWorldStewardship.compatibilityReport(w,"26.2"));
        try{d.commitRehearsal(r.id());throw new IllegalStateException("premature commit");}
        catch(IllegalArgumentException expected){log(expected);}
        d.markMigrated(r.id(),"Cold copy restored into isolated 26.2 instance");
        Files.writeString(lab.resolve("rehearsal"),r.id());
        long now=System.currentTimeMillis();
        var g=new AssetRevision("source","GAEA","OceanProbe_Out.png",hash("render/OceanProbe_Out.png"),256,384,383,511,512,512,.25,62,"NORTH_UP",now,"PNG16");
        var p=new AssetRevision("export","WORLDPAINTER","r.0.0.mca",hash("export/OCProbe/region/r.0.0.mca"),256,384,383,511,128,128,1,62,"NORTH_UP",now,hash("OCProbe.world"));
        OceanCanvasPlanLibraryData.get(w).putTerrainAsset(new TerrainAsset(id,"Probe",List.of(),256,384,383,511,62,"APPROVED",List.of(g,p),"source","export","north up offset +256 +384 "+hash("surface.bin"),"Heightfield"));
        var f=preflight(w,id);
        log(f);
        check(f.ready(),"preflight");
        var result=commit(w,id,actor);
        log(result);
        check(result.startsWith("Committed"),result);
        check(acknowledgeDeployed(w,id,"stale",actor).contains("rejected"),"stale");
        Files.writeString(lab.resolve("manifest"),f.fingerprint());
    }
    static int scan(ServerLevel w){
        int bad=0;
        for(int cx=15;cx<=24;cx++)for(int cz=23;cz<=32;cz++){
            var c=w.getChunk(cx,cz);
            check(c.getBlockEntities().isEmpty(),"block entities "+c.getPos());
            for(int x=cx*16;x<cx*16+16;x++)for(int z=cz*16;z<cz*16+16;z++){
                for(int y=-64;y<320;y++){
                    var b=c.getBlockState(new BlockPos(x,y,z));
                    boolean ok=y==-64?b.is(Blocks.BEDROCK):y<40?b.is(Blocks.STONE):y==40?b.is(Blocks.SAND):
                        y<=62?b.getFluidState().isSource() && (b.is(Blocks.WATER)||b.is(Blocks.KELP)||b.is(Blocks.KELP_PLANT)||b.is(Blocks.SEAGRASS)||b.is(Blocks.TALL_SEAGRASS)):b.isAir();
                    if(!ok && ++bad<5)log(x+" "+y+" "+z+" "+b);
                }
            }
        }
        log("9830400 cells mismatches="+bad);
        return bad;
    }
    static void damage(ServerLevel w){
        check(scan(w)==0,"baseline");
        var pos=new BlockPos(256,40,384);
        var before=w.getBlockState(pos);
        w.setBlock(pos,Blocks.GRAVEL.defaultBlockState(),18);
        check(scan(w)==1,"fault");
        w.setBlock(pos,before,18);
        check(scan(w)==0,"repair");
        OceanCanvasTerrainStateData.get(w).set(net.minecraft.world.level.ChunkPos.pack(15,23),OceanCanvasTerrainStateData.TerrainState.CANVAS);
        var report=OceanCanvasDeepHealthService.scan(w,32);
        log(report);
        check(report.mismatches()==1,"metadata");
        var repair=OceanCanvasDeepHealthService.repairMetadata(w);
        log(repair);
        check(repair.repaired()==1 && OceanCanvasDeepHealthService.scan(w,32).healthy(),"metadata repair");
    }
    static void terrain(ServerLevel w,boolean write)throws Exception{
        String fp=Files.readString(lab.resolve("manifest"));
        var f=preflight(w,id);
        check(f.fingerprint().equals(fp) && f.ready(),f);
        check(hash("surface.bin").equals("aa1b63e18e2188d1bd3c485e49cc4b38fb940553c7197fb15dd174308d3624b6"),"heightfield");
        byte[] field=Files.readAllBytes(lab.resolve("surface.bin"));
        check(OceanCanvasDeepHealthService.scan(w,32).healthy(),"health");
        if(write)check(scan(w)==0,"restart");
        for(int i=0;i<16384;i++){
            int x=256+i%128,z=384+i/128,h=field[i];
            for(int y=41;y<=h;y++){
                var pos=new BlockPos(x,y,z);
                if(write)w.setBlock(pos,Blocks.STONE.defaultBlockState(),18);
                check(w.getBlockState(pos).is(Blocks.STONE),pos);
            }
            int top=w.getHeight(Types.OCEAN_FLOOR,x,z);
            check(top==h+1,x+" "+z+" expected "+h+" top "+top);
            check(w.getHeight(Types.WORLD_SURFACE,x,z)==Math.max(63,h+1),"surface");
            if(!write)check(w.getBrightness(net.minecraft.world.level.LightLayer.SKY,new BlockPos(x,Math.max(h+1,63),z))==15,"sky");
        }
        log("16384 columns match write="+write);
        String result=write?acknowledgeDeployed(w,id,fp,actor):verify(w,id,fp,actor,"Restart 16384 columns match surface.bin, ocean floor, surface and sky light");
        log(result);
        check(result.startsWith(write?"Deployment recorded":"Terrain Asset"),result);
        if(!write){
            var d=OceanCanvasForeverWorldStewardshipData.get(w);
            String r=Files.readString(lab.resolve("rehearsal"));
            d.validateRehearsal(r,true,"Restored baseline, repaired damage, restarted and verified terrain");
            log(d.commitRehearsal(r).status());
        }
    }
    static void run(ServerLevel w,String phase)throws Exception{
        check(Path.of("").toRealPath().equals(lab.resolve("server").toRealPath()),"wrong directory");
        Path dir=Path.of("world/oceancanvas-native");
        check(Files.mismatch(dir.resolve("creation.saved"),dir.resolve("creation.intent"))==-1,"receipt");
        try(var in=new java.io.DataInputStream(Files.newInputStream(dir.resolve("creation.saved")))){
            check(in.readInt()==1 && new UUID(in.readLong(),in.readLong()).toString().equals(job),"identity");
        }
        switch(phase){
            case "record" -> {
                for(String line:Files.readAllLines(lab.resolve("review.txt"))){
                    String[] pair=line.split(" ",2);
                    log(OceanCanvasReleaseReadiness.certify(w,pair[0],"QA",pair[1]));
                }
            }
            case "damage" -> damage(w);
            case "deploy" -> terrain(w,true);
            case "verify" -> terrain(w,false);
            case "prepare" -> prepare(w);
            default -> throw new IllegalArgumentException(phase);
        }
        log("OK "+phase);
    }
    public void onInitialize(){
        ServerLifecycleEvents.SERVER_STARTED.register(server->{
            try {run(server.overworld(),System.getProperty("oc.phase"));}
            catch(Exception e){log(e);e.printStackTrace();}
            finally {server.halt(false);}
        });
    }
}
