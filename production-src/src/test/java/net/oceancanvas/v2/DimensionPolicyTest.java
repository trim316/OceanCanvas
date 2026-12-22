package net.oceancanvas.v2;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import net.oceancanvas.v2.Projects.*;
import net.oceancanvas.v2.RegionJob.Region;
import static net.oceancanvas.mod.project.OceanCanvasProjectData.RegionStage.*;
import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DimensionPolicyTest {
    @Test void expansionRateRequiresUsableDimensionSample(){
        net.minecraft.SharedConstants.tryDetectVersion();
        net.minecraft.server.Bootstrap.bootStrap();
        assertEquals(0,StudioCanvas.rate(31,1_000_000_000L));
        assertEquals(0,StudioCanvas.rate(64,0));
        assertEquals(0,StudioCanvas.rate(1_562_501,1_000_000_000L));
        assertEquals(7,StudioCanvas.rate(64,8_305_537_700L));
        assertEquals(1,StudioCanvas.rate(32,50_000_000_000L));
        assertEquals(375,StudioCanvas.rate(1_562_500,4_160_000_000_000L));
    }
    @Test void sharedCheckpointBudget(){
        net.minecraft.SharedConstants.tryDetectVersion();
        net.minecraft.server.Bootstrap.bootStrap();
        assertEquals(16384,StudioCanvas.checkpointInterval(1));
        for(int n=2;n<=192;n++){
            int interval=StudioCanvas.checkpointInterval(n);
            assertTrue(interval>0&&interval*n<=8192);
        }
    }
    @Test void separateRevisionsForIdenticalPlans(){
        var a=new PlanChannel.Sheet(java.util.List.of(),java.util.List.of(),"oceancanvas:studio");
        var b=new PlanChannel.Sheet(java.util.List.of(),java.util.List.of(),"oceancanvas:canvas_ruby");
        var old=PlanChannel.JSON.fromJson("{\"paths\":[],\"images\":[]}",PlanChannel.Sheet.class);
        assertEquals("minecraft:overworld",old.worldKey());
        assertNotEquals(new PlanChannel.Snapshot(true,"",PlanChannel.JSON.toJson(a)).revision(),
                        new PlanChannel.Snapshot(true,"",PlanChannel.JSON.toJson(b)).revision());
    }

    static String token(String message){return message.substring(message.lastIndexOf(' ')+1);}
    @Test void inheritsBothPoliciesAndKeepsLocks(@TempDir Path dir)throws Exception{
        var area=new CanvasGeometry(-512,-512,512,512);
        var rules=new RegionProtection(dir);
        String preview=rules.policy(new String[]{"policy","Bay","protect"});
        rules.policy(new String[]{"policy","Bay","protect",token(preview)});
        assertThrows(IOException.class,()->rules.policy(new String[]{"policy","Bay","protect",token(preview)}));
        var child=new Region(-1,0);
        var sibling=new Region(0,0);
        rules.update(area,java.util.Set.of(child),rules.revision(),"assign","Bay/Port/A");
        rules.update(area,java.util.Set.of(sibling),rules.revision(),"assign","Bays");
        var quiet=rules.policy(new String[]{"policy","Bay/Port","quiet"});
        rules.policy(new String[]{"policy","Bay/Port","quiet",token(quiet)});
        var reload=new RegionProtection(dir);
        assertTrue(reload.quiet(-1,0));
        assertFalse(reload.quiet(0,0));
        assertEquals(java.util.Set.of(child),reload.locks());
        assertThrows(IOException.class,()->reload.update(area,child,reload.revision(),false));
        var clear=reload.policy(new String[]{"policy","Bay","clear"});
        reload.policy(new String[]{"policy","Bay","clear",token(clear)});
        assertTrue(reload.locks().contains(child));
        reload.update(area,child,reload.revision(),false);
        assertTrue(reload.quiet(-1,0));
    }
    static Item task(int id,int parent,boolean complete){
        return new Item(id,Kind.TASK,"Dock","",0,63,0,0,0,complete?COMPLETE:RESERVED,java.util.List.of(),
            new TaskInfo(parent,3,1,"","","",java.util.List.of()));
    }
    @Test void parentsMustExistAndCannotFinishBeforeChildren(){
        Projects.validate(List.of(task(1,0,false),task(2,1,true)));
        assertThrows(IllegalArgumentException.class,()->Projects.validate(List.of(task(1,0,true),task(2,1,false))));
        assertThrows(IllegalArgumentException.class,()->Projects.validate(List.of(task(1,2,false),task(2,1,false))));
        assertThrows(IllegalArgumentException.class,()->Projects.validate(List.of(task(1,2,false))));
    }
    @Test void namedDimensionJournalNeverUsesOverworld(@TempDir Path dir)throws Exception{
        net.minecraft.SharedConstants.tryDetectVersion();
        net.minecraft.server.Bootstrap.bootStrap();
        var model=new StudioCanvas(dir,new CanvasGeometry(-32,-32,32,32),"canvas_coast");
        var names=RecoveryTransaction.regions(-1,-1,0,0,true,model);
        assertEquals(12,names.size());
        assertTrue(names.stream().allMatch(s->s.startsWith("dimensions/oceancanvas/canvas_coast/")));
        assertThrows(IOException.class,()->new StudioCanvas(dir,new CanvasGeometry(-32,-32,32,32),"../coast"));
    }
}
