package net.oceancanvas.v2;

public final class CanvasGeometryTest {
    private static void require(boolean value) {
        if (!value) throw new AssertionError("Canvas geometry regression");
    }
    public static void main(String[] args) {
        var g = new CanvasGeometry(-2000,-2000,2000,2000);
        require(g.intersectingChunks() == 62500);
        require(g.coverage(-125,-125) == CanvasGeometry.Coverage.FULL);
        require(g.coverage(125,0) == CanvasGeometry.Coverage.OUTSIDE);
        require(g.coverage(-126,0) == CanvasGeometry.Coverage.OUTSIDE);
        require(g.contains(-2000,-2000) && !g.contains(2000,0));
        require(g.permitsDirectGeneration(0,0,true,false));
        require(!g.permitsDirectGeneration(0,0,false,false));
        require(!g.permitsDirectGeneration(0,0,true,true));
        var p = new CanvasGeometry(-1000,-1000,1000,1000);
        require(p.intersectingChunks() == 15876);
        require(p.coverage(-63,0) == CanvasGeometry.Coverage.PARTIAL);
        require(!p.permitsDirectGeneration(-63,0,true,false));
        require(new CanvasGeometry(-10000,-10000,10000,10000).intersectingChunks() == 1562500);
        System.out.println("CanvasGeometryTest PASS");
    }
}
