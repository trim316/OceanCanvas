package net.oceancanvas.v2;

import java.util.*;

/** D8 runoff over the visible height samples. Unloaded cells do not receive water. */
public final class TerrainStudy {
    public static final int UNKNOWN=-999;
    public record Flow(int[] downstream,int[] outlet,int[] accumulation){}
    public static Flow drainage(int[] h,int width){
        if(width<=0||h.length%width!=0)throw new IllegalArgumentException();
        int[] next=new int[h.length];
        Arrays.fill(next,-1);
        var queue=new ArrayDeque<Integer>();
        // Steepest descent, weighting diagonal distance. Seed plateau routing at spill points.
        for(int i=0;i<h.length;i++){
            if(h[i]==UNKNOWN)continue;

            double steep=0;
            for(int dz=-1;dz<=1;dz++)for(int dx=-1;dx<=1;dx++){
                int j=i+dz*width+dx;
                if(i==j||i%width+dx<0||i%width+dx>=width||j<0||j>=h.length||h[j]==UNKNOWN)continue;
                double grade=(h[i]-h[j])/(dx*dz==0?1:Math.sqrt(2));
                if(grade>steep){steep=grade;next[i]=j;}
            }
            if(next[i]!=-1)queue.add(i);
        }
        while(!queue.isEmpty()){
            int i=queue.removeFirst();
            for(int dz=-1;dz<=1;dz++)for(int dx=-1;dx<=1;dx++){
                int j=i+dz*width+dx;
                if(i%width+dx<0||i%width+dx>=width||j<0||j>=h.length||h[j]!=h[i]||next[j]!=-1)continue;
                next[j]=i;queue.add(j);
            }
        }
        return accumulate(h,next);
    }
    public record Flood(int[] surface,int[] depth,Flow flow){}
    /** Priority flood. A map boundary or a missing neighbour is an open outlet. */
    public static Flood flood(int[] h,int width){
        if(width<=0||h.length%width!=0)throw new IllegalArgumentException();
        int[] surface=h.clone(),depth=new int[h.length],next=new int[h.length];
        Arrays.fill(next,-1);
        var seen=new boolean[h.length];
        var frontier=new PriorityQueue<Integer>(Comparator.<Integer>comparingInt(i->surface[i]).thenComparingInt(i->i));
        for(int i=0;i<h.length;i++){
            if(h[i]==UNKNOWN)continue;
            boolean edge=i<width||i>=h.length-width||i%width==0||i%width==width-1;
            if(!edge)for(int dz=-1;dz<=1;dz++)for(int dx=-1;dx<=1;dx++)
                if(h[i+dz*width+dx]==UNKNOWN)edge=true;
            if(edge){seen[i]=true;frontier.add(i);}
        }
        while(!frontier.isEmpty()){
            int i=frontier.remove();
            for(int dz=-1;dz<=1;dz++)for(int dx=-1;dx<=1;dx++){
                int j=i+dz*width+dx;
                if(i%width+dx<0||i%width+dx>=width||j<0||j>=h.length||seen[j]||h[j]==UNKNOWN)continue;
                seen[j]=true;
                next[j]=i;
                surface[j]=Math.max(surface[i],h[j]);
                depth[j]=surface[j]-h[j];
                frontier.add(j);
            }
        }
        // Prefer steepest descent wherever possible. Flat spill paths retain flood order.
        var steep=drainage(surface,width).downstream();
        for(int i=0;i<h.length;i++)if(steep[i]>=0&&surface[steep[i]]<surface[i])next[i]=steep[i];
        return new Flood(surface,depth,accumulate(h,next));
    }
    private static Flow accumulate(int[] h,int[] next){
        int[] incoming=new int[h.length],count=new int[h.length],outlet=new int[h.length];
        Arrays.fill(outlet,-1);
        for(int i=0;i<h.length;i++)if(h[i]!=UNKNOWN)count[i]=1;
        var queue=new ArrayDeque<Integer>();
        for(int n:next)if(n>=0)incoming[n]++;
        for(int i=0;i<h.length;i++)if(h[i]!=UNKNOWN&&incoming[i]==0)queue.add(i);
        int[] order=new int[h.length];
        int used=0;
        while(!queue.isEmpty()){
            int i=queue.removeFirst(),j=next[i];
            order[used++]=i;
            if(j<0)continue;
            count[j]+=count[i];
            if(--incoming[j]==0)queue.add(j);
        }
        while(used>0){
            int i=order[--used];
            outlet[i]=next[i]<0?i:outlet[next[i]];
        }
        return new Flow(next,outlet,count);
    }

    /** Piecewise linear stationing matches the editor's vertex elevations. */
    public static final class Route {
        private final int[][] points;
        private final double[] distance;
        public Route(int[][] points){
            if(points.length<2)throw new IllegalArgumentException();
            this.points=points;
            distance=new double[points.length];
            for(int i=1;i<points.length;i++)distance[i]=distance[i-1]+Math.hypot(points[i][0]-points[i-1][0],points[i][1]-points[i-1][1]);
        }
        public double length(){return distance[distance.length-1];}
        public int coordinate(double fraction,int axis){
            double at=Math.clamp(fraction,0,1)*length();
            int i=Arrays.binarySearch(distance,at);
            if(i>=0)return points[i][axis];
            i=-i-1;
            double t=(at-distance[i-1])/(distance[i]-distance[i-1]);
            return (int)Math.round(points[i-1][axis]*(1-t)+points[i][axis]*t);
        }
    }
}
