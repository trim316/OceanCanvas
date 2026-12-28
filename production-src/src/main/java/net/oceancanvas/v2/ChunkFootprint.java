package net.oceancanvas.v2;

import java.io.IOException;
import java.util.Arrays;
import java.util.BitSet;

/** A protected block center locks its terrain chunk. Coordinates are inclusive. */
final class ChunkFootprint {
    private final CanvasGeometry area;
    final BitSet mask=new BitSet();
    private long remaining=100_000_000L;
    ChunkFootprint(CanvasGeometry area){this.area=area;}

    void rectangle(long x,long z,long right,long bottom)throws IOException{
        if(x>right||z>bottom)throw new IOException("Inverted bounds");
        x=Math.max(x,area.minX());z=Math.max(z,area.minZ());
        right=Math.min(right,area.maxXExclusive()-1L);
        bottom=Math.min(bottom,area.maxZExclusive()-1L);
        if(x>right||z>bottom)return;
        int start=(int)(x>>4),end=(int)(right>>4);
        charge((end-start+1L)*((bottom>>4)-(z>>4)+1));
        for(int row=(int)(z>>4);row<=bottom>>4;row++)
            mask.set(ChunkJob.key(start,row),ChunkJob.key(end,row)+1);
    }
    private void charge(long count)throws IOException{
        remaining-=count;
        if(remaining<0)throw new IOException("Historical protection footprint too complex");
    }
    void polygon(int[] points)throws IOException{
        if(points.length<6||points.length%2!=0||points.length>32768)
            throw new IOException("Malformed polygon");
        int first=Integer.MAX_VALUE,last=Integer.MIN_VALUE;
        for(int i=1;i<points.length;i+=2){
            first=Math.min(first,points[i]);last=Math.max(last,points[i]);
        }
        first=Math.max(first,area.minZ());last=Math.min(last,area.maxZExclusive());
        if(first>=last)return;
        charge((long)(last-first)*points.length/2);
        double[] crosses=new double[points.length/2];
        for(int z=first;z<last;z++){
            int count=0;
            for(int i=0,j=points.length-2;i<points.length;j=i,i+=2){
                double a=points[i+1],b=points[j+1];
                if((a>z+0.5)!=(b>z+0.5))
                    crosses[count++]=((double)points[j]-points[i])*(z+0.5-a)/(b-a)+points[i];
            }
            if((count&1)!=0)throw new IOException("Unpaired polygon edge");
            Arrays.sort(crosses,0,count);
            for(int i=0;i<count;i+=2){
                long x=(long)Math.ceil(crosses[i]-0.5);
                long right=(long)Math.ceil(crosses[i+1]-0.5)-1;
                if(x<=right)rectangle(x,z,right,z);
            }
        }
    }
}
