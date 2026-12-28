package net.oceancanvas.v2;

import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class ProtectionAndSurveyTest {
    @TempDir Path dir;

    @Test void concavePolygonAndNegativeEdge() throws IOException {
        var f=new ChunkFootprint(new CanvasGeometry(-250,-250,250,250));
        f.polygon(new int[]{-32,-32,0,-32,0,-16,-16,-16,-16,0,-32,0});
        var locks=new ChunkLocks(f.mask);
        assertEquals(3,f.mask.cardinality());
        assertTrue(locks.has(-2,-2));
        assertTrue(locks.has(-2,-1));
        assertTrue(locks.has(-1,-2));
        assertFalse(locks.has(-1,-1));
        assertThrows(IOException.class,()->f.polygon(new int[5]));
    }

    @Test void fullCanvasSnapshotAndDamage() throws IOException {
        var f=new ChunkFootprint(new CanvasGeometry(-10000,-10000,10000,10000));
        f.rectangle(Long.MIN_VALUE,Long.MIN_VALUE,Long.MAX_VALUE,Long.MAX_VALUE);
        var locks=new ChunkLocks(f.mask);
        f.mask.clear();
        assertEquals(1562500,locks.copy().cardinality());
        Path file=dir.resolve(ChunkLocks.FILE);
        locks.write(file);
        assertTrue(locks.same(ChunkLocks.read(file)));
        byte[] bytes=Files.readAllBytes(file);
        bytes[12]^=1;
        Files.write(file,bytes);
        assertThrows(IOException.class,()->ChunkLocks.read(file));
    }

    @Test void checkpointIsBoundToSurvey() throws IOException {
        Path file=dir.resolve("scan");
        var scan=new SurveyCheckpoint(new byte[]{2,3,4},List.of("detail"));
        scan.write(file,"a");
        assertNull(SurveyCheckpoint.read(file,"b",4));
        var read=SurveyCheckpoint.read(file,"a",4);
        assertArrayEquals(scan.codes(),read.codes());
        assertEquals(scan.findings(),read.findings());
        assertThrows(IOException.class,()->SurveyCheckpoint.read(file,"a",3));
        var bytes=Files.readAllBytes(file);
        bytes[10]^=1;
        Files.write(file,bytes);
        assertThrows(IOException.class,()->SurveyCheckpoint.read(file,"a",4));
        Files.write(file,new byte[15]);
        assertThrows(IOException.class,()->SurveyCheckpoint.read(file,"a",4));
    }
}
