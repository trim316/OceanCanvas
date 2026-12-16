package test;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.oceancanvas.mod.project.*;
import java.nio.file.*;

public class ProjectAudit implements ModInitializer {
    public void onInitialize(){
        ServerLifecycleEvents.SERVER_STARTED.register(server->{
            if(!Path.of("").toAbsolutePath().normalize().toString().equals(System.getProperty("oc.labdir"))
                || !Files.isRegularFile(Path.of("oc12-fixture")))throw new IllegalStateException("lab only");
            var w=server.overworld();
            var floor=new BlockPos(0,40,0);
            var monument=new BlockPos(-299,49,-302);
            var other=new BlockPos(-300,48,-304);
            if("inject".equals(System.getProperty("oc.phase"))){
                if(!w.getBlockState(floor).is(Blocks.SAND)||w.getBlockState(monument).is(Blocks.WATER))
                    throw new IllegalStateException("wrong fixture");
                w.setBlock(floor,Blocks.GRAVEL.defaultBlockState(),18);
                w.setBlock(monument,Blocks.WATER.defaultBlockState(),18);
                w.setBlock(other,Blocks.OBSIDIAN.defaultBlockState(),18);
                OceanCanvasTerrainStateData.get(w).set(0L,OceanCanvasTerrainStateData.TerrainState.CANVAS);
                System.out.println("HEALTH injected "+OceanCanvasDeepHealthService.scan(w,32));
            }else{
                if(!w.getBlockState(floor).is(Blocks.SAND)||w.getBlockState(monument).is(Blocks.WATER)
                    || !w.getBlockState(other).is(Blocks.OBSIDIAN)||!OceanCanvasDeepHealthService.scan(w,32).healthy())
                    throw new IllegalStateException("recovery failed");
                System.out.println("HEALTH restart PASS repaired="+w.getBlockState(monument)+" preserved obsidian, floor and seal");
                server.halt(false);
            }
        });
    }
}