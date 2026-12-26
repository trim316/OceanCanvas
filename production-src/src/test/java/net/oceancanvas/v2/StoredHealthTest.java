package net.oceancanvas.v2;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class StoredHealthTest {
    @Test void decodesPaddedLongsWithoutCrossingWords(){
        assertEquals(15,StoredHealth.packed(new long[]{-1L,0},4,15));
        assertEquals(0,StoredHealth.packed(new long[]{-1L,0},4,16));
        assertEquals(11,StoredHealth.packed(new long[]{-1L,11},5,12));
        assertEquals(127,StoredHealth.packed(new long[]{-1L,127},9,7));
        assertEquals(105,StoredHealth.packed(new long[]{105L<<54},9,6));
        assertEquals(2049,StoredHealth.packed(new long[]{-1L,2049},12,5));
        assertThrows(IndexOutOfBoundsException.class,()->StoredHealth.packed(new long[36],9,255));
    }

    @Test void coversPartialNegativeAndMaximumChunks(){
        assertEquals(1024,new StoredHealth(new CanvasGeometry(-250,-250,250,250)).total);
        assertEquals(1562500,new StoredHealth(new CanvasGeometry(-10000,-10000,10000,10000)).total);
    }
    @Test void clipsSelectionToCanvasAndKeepsResultsDistinct(){
        var bits=new java.util.BitSet();
        bits.set(0);
        var scan=new StoredHealth(new CanvasGeometry(-250,-250,250,250),true,bits);
        assertEquals(256,scan.total);
        scan.mark(-16,-16,null);
        scan.mark(-1,-1,"Floor");
        assertEquals("All columns passed",scan.describe(-16,-16));
        assertEquals("Unexpected terrain",scan.describe(-1,-1));
        assertEquals("Not scanned",scan.describe(0,0));
        assertEquals("Outside survey",scan.describe(Integer.MAX_VALUE,0));
        assertEquals(0,new StoredHealth(new CanvasGeometry(-250,-250,250,250),true,new java.util.BitSet()).total);
    }
}
