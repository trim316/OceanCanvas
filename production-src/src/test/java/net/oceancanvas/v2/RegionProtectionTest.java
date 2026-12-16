package net.oceancanvas.v2;

import java.io.IOException;
import java.nio.file.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;
import java.util.Set;
import net.oceancanvas.v2.RegionJob.Region;

class RegionProtectionTest {
    @TempDir Path dir;
    final CanvasGeometry area=new CanvasGeometry(-10000,-10000,10000,10000);
    @Test void negativeEdgeAndStaleConfirmation() throws Exception {
        var locks=new RegionProtection(dir);
        var r=new Region(-20,-20);
        var revision=locks.revision();
        assertEquals(1600,locks.grid(area,Set.of()).length());
        assertEquals('E',locks.grid(area,Set.of()).charAt(0));
        locks.update(area,r,revision,true);
        assertThrows(IOException.class,()->locks.update(area,r,revision,false));
        var other=new RegionProtection(dir);
        assertTrue(RegionJob.includes(other.locks(),-10000,-10000));
        assertEquals('L',other.grid(area,Set.of()).charAt(0));
        other.update(area,r,other.revision(),false);
        assertTrue(new RegionProtection(dir).locks().isEmpty());
    }
    @Test void externalChangesAndOutsideRefused() throws Exception {
        var locks=new RegionProtection(dir);
        var small=new CanvasGeometry(-250,-250,250,250);
        assertThrows(IOException.class,()->locks.update(small,new Region(1,0),locks.revision(),true));
        Files.writeString(dir.resolve(RegionJob.LOCKS),"0 0\n");
        assertThrows(IOException.class,()->locks.update(small,new Region(-1,0),locks.revision(),true));
        assertEquals("0 0\n",Files.readString(dir.resolve(RegionJob.LOCKS)));
    }

    @Test void batchesAndZoneRules() throws Exception {
        var a=new RegionProtection(dir);
        var cells=Set.of(new Region(-1,0),new Region(0,-1));
        var first=a.revision();
        a.update(area,cells,first,"assign","Port");
        assertThrows(IOException.class,()->a.update(area,cells,first,"protect",""));
        assertThrows(IOException.class,()->a.update(area,cells,a.revision(),"assign","a,b"));
        a.update(area,cells,a.revision(),"protect","");
        var b=new RegionProtection(dir);
        assertEquals(cells,b.locks());
        assertEquals(2,java.util.Arrays.stream(b.zones(area).split(",")).filter("Port"::equals).count());
        assertThrows(IOException.class,()->b.update(new CanvasGeometry(-250,-250,250,250),
            Set.of(new Region(-1,0),new Region(1,0)),b.revision(),"unlock",""));
        assertEquals(cells,b.locks());
        b.update(area,cells,b.revision(),"clear","");
        assertFalse(new RegionProtection(dir).zones(area).contains("Port"));
        assertEquals(cells,b.locks());
        b.update(area,cells,b.revision(),"unlock","");
        assertTrue(new RegionProtection(dir).locks().isEmpty());
    }

    @Test void healthDetectsOutOfBandRegionChanges() throws Exception {
        var a=new RegionProtection(dir);
        assertTrue(a.intact());
        Files.writeString(dir.resolve("zones.regions"),"0 0 Harbor\n");
        assertFalse(a.intact());
        var b=new RegionProtection(dir);
        assertTrue(b.intact());
        Files.writeString(dir.resolve(RegionJob.LOCKS),"0 0\n");
        assertFalse(b.intact());
    }
}
