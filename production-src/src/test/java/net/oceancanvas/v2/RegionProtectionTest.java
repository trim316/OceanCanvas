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
}
