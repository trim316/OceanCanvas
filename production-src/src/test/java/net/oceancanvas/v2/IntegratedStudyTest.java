package net.oceancanvas.v2;

import java.util.*;
import java.awt.Rectangle;
import java.awt.geom.Area;
import net.oceancanvas.v2.Projects.*;
import static net.oceancanvas.mod.project.OceanCanvasProjectData.RegionStage.*;
import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class IntegratedStudyTest {
    private Item task(int id,boolean done,Integer... refs){
        return new Item(id,Kind.TASK,"Task","",0,63,0,0,refs.length==0?0:refs[0],done?COMPLETE:RESERVED,
            Arrays.stream(refs).skip(1).toList());
    }
    @Test void secondaryDependenciesBlockCompletionAndCycles(){
        Projects.validate(List.of(task(1,true,2,3),task(2,true),task(3,true)));
        assertThrows(IllegalArgumentException.class,()->Projects.validate(List.of(task(1,true,2,3),task(2,true),task(3,false))));
        assertThrows(IllegalArgumentException.class,()->Projects.validate(List.of(task(1,false,2,3),task(2,false),task(3,false,1))));
        assertThrows(IllegalArgumentException.class,()->Projects.validate(List.of(task(1,false,2,3),task(2,false))));
    }
    @Test void oldJsonHasNoExtras(){
        var json=Projects.JSON.toJsonTree(task(1,false,2)).getAsJsonObject();
        json.remove("extraNeeds");
        assertEquals(List.of(2),Projects.JSON.fromJson(json,Item.class).requirements());
    }
    @Test void holesAndIslandsPreserveCoverage(){
        var area=new Area(new Rectangle(-32,-32,64,64));
        area.subtract(new Area(new Rectangle(-20,-20,24,30)));
        area.subtract(new Area(new Rectangle(12,-25,6,50)));
        area.add(new Area(new Rectangle(-16,-16,4,4)));
        area.add(new Area(new Rectangle(70,70,30,30)));
        var all=new Area();
        for(var ring:PlanRegions.parts(area)){
            var p=new java.awt.Polygon();
            for(var pt:ring)p.addPoint(pt.x(),pt.z());
            var overlap=new Area(p);
            overlap.intersect(all);
            assertTrue(overlap.isEmpty());
            all.add(new Area(p));
        }
        all.exclusiveOr(area);
        assertTrue(all.isEmpty());
    }
    @Test void basinsConserveContributingCells(){
        var random=new Random(1234);
        for(int trial=0;trial<100;trial++){
            int[] heights=random.ints(323,-8,16).toArray();
            heights[trial]=TerrainStudy.UNKNOWN;
            var flood=TerrainStudy.flood(heights,17);
            int total=0;
            for(int i=0;i<heights.length;i++){
                var flow=flood.flow();
                if(i==trial){assertEquals(-1,flow.outlet()[i]);continue;}
                assertTrue(flow.outlet()[i]>=0);
                assertEquals(heights[i]+flood.depth()[i],flood.surface()[i]);
                int next=flow.downstream()[i];
                if(next<0)total+=flow.accumulation()[i];
                else assertTrue(flood.surface()[next]<=flood.surface()[i]);
            }
            assertEquals(322,total);
        }
    }
}
