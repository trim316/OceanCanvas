package net.oceancanvas.v2;

import java.awt.geom.*;
import java.util.*;
import net.oceancanvas.mod.project.OceanCanvasPlanningData.Point;

/** Convert an even-odd Boolean result into editable, closed, hole-free paths. */
public final class PlanRegions {
    private PlanRegions(){}
    public static List<List<Point>> parts(Area area){
        var rings=rings(area);
        if(rings.size()<=1)return rings;
        var parts=new ArrayList<List<Point>>();
        var cuts=new TreeSet<Integer>();
        for(var ring:rings){
            long twice=0;
            Point prev=ring.getLast();
            for(Point p:ring){
                twice+=(long)prev.x()*p.z()-(long)p.x()*prev.z();
                prev=p;
            }
            // Area traverses holes counterclockwise. Cutting at both extrema opens each hole.
            if(twice>0){
                var span=ring.stream().mapToInt(Point::x).summaryStatistics();
                cuts.add(span.getMin());cuts.add(span.getMax());
            }
        }
        if(cuts.isEmpty())return rings;
        var box=area.getBounds();
        cuts.add(box.x);cuts.add(box.x+box.width);
        int x=cuts.first();
        for(int end:cuts){
            if(x==end)continue;
            var piece=new Area(new Rectangle2D.Double(x,box.y,end-x,box.height));
            piece.intersect(area);
            parts.addAll(rings(piece));
            if(parts.size()>128)throw new IllegalArgumentException("Too many parts");
            x=end;
        }
        return parts;
    }
    private static List<List<Point>> rings(Area shape){
        var out=new ArrayList<List<Point>>();
        var xy=new double[6];
        for(var it=shape.getPathIterator(null);!it.isDone();it.next()){
            int type=it.currentSegment(xy);
            if(type==PathIterator.SEG_CLOSE)continue;
            if(type==PathIterator.SEG_MOVETO)out.add(new ArrayList<>());
            var ring=out.getLast();
            var pt=new Point((int)Math.round(xy[0]),(int)Math.round(xy[1]));
            if(ring.isEmpty()||!ring.getLast().equals(pt))ring.add(pt);
        }
        for(var ring:out){
            if(ring.size()>1&&ring.getFirst().equals(ring.getLast()))ring.removeLast();
            if(ring.size()<3||ring.size()>512)throw new IllegalArgumentException("Degenerate part");
        }
        return out;
    }
}
