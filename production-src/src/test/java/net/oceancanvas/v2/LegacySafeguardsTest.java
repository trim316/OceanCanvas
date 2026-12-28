package net.oceancanvas.v2;

import java.io.IOException;
import java.util.Set;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import net.oceancanvas.v2.RegionJob.Region;

class LegacySafeguardsTest {
    @Test void inclusivelyClipsBothAxesAndDeduplicates()throws Exception{
        var plan=new LegacySafeguards(new CanvasGeometry(-513,-1,513,512));
        plan.rectangle(-514,-50,-513,0);
        plan.rectangle(-513,0,-513,0);
        plan.rectangle(512,511,999,999);
        plan.rectangle(513,0,600,100);
        assertEquals(Set.of(new Region(-2,-1),new Region(-2,0),new Region(1,0)),plan.targets());
    }
    @Test void clipsBeforeExpandingOversizedRecords()throws Exception{
        var plan=new LegacySafeguards(new CanvasGeometry(-10000,-10000,10000,10000));
        plan.rectangle(Long.MIN_VALUE,Long.MIN_VALUE,Long.MAX_VALUE,Long.MAX_VALUE);
        assertEquals(1600,plan.targets().size());
    }
    @Test void refusesReversedBounds(){
        var plan=new LegacySafeguards(new CanvasGeometry(-250,-250,250,250));
        assertThrows(IOException.class,()->plan.rectangle(1,0,-1,0));
        assertTrue(plan.targets().isEmpty());
    }
}
