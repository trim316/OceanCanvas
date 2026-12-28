package net.oceancanvas.v2;

import java.util.ArrayDeque;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import net.minecraft.nbt.CompoundTag;
import java.util.BitSet;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;

/** Read only. Reads use the server's own IO queue, never region files or chunk tickets. */
final class StoredHealth {
    record Read(int x, int z, CompletableFuture<Optional<CompoundTag>> future) {}
    private final ArrayDeque<Read> pending = new ArrayDeque<>();
    private final int west, north, width;
    final int total;
    private final int height;
    private final BitSet remaining=new BitSet();
    private final byte[] result;
    final boolean deep;
    private static final String[] LABELS={"Not scanned","Sample passed","All columns passed","Boundary",
        "Protected or restored","Occupied","Missing","Incomplete","Unlit","Coordinates","Read or format error",
        "Heightmap","Unexpected terrain","Section layout"};

    StoredHealth(CanvasGeometry area){this(area,false,null);}

    StoredHealth(CanvasGeometry area,boolean deep,BitSet selection) {
        this.deep=deep;
        west=area.minX()>>4;
        north=area.minZ()>>4;
        width=((area.maxXExclusive()-1)>>4)-west+1;
        height=((area.maxZExclusive()-1)>>4)-north+1;
        result=new byte[Math.multiplyExact(width,height)];
        if(selection==null)remaining.set(0,result.length);
        else{
            int side=2*((area.radius()+511)/512);
            for(int i=selection.nextSetBit(0);i>=0;i=selection.nextSetBit(i+1)){
                int x=(i%side-side/2)*32-west,z=(i/side-side/2)*32-north;
                int left=Math.max(0,x),right=Math.min(width,x+32);
                if(left>=right)continue;
                for(int row=Math.max(0,z);row<Math.min(height,z+32);row++)
                    remaining.set(row*width+left,row*width+right);
            }
        }
        total=remaining.cardinality();
    }

    void mark(int x,int z,String fault){
        int code=deep?2:1;
        if(fault!=null){
            code=fault.startsWith("Heightmap")?11:fault.endsWith("section")?13:12;
            for(int i=3;i<=10;i++)if(LABELS[i].equals(fault))code=i;
        }
        result[(z-north)*width+x-west]=(byte)code;
    }

    String describe(int x,int z){
        if(x<west||z<north||x>=west+width||z>=north+height)return "Outside survey";
        return LABELS[result[(z-north)*width+x-west]];
    }

    SurveyCheckpoint checkpoint(int count,java.util.List<String> findings){
        if(!deep||total!=result.length||count<=0||count>=total)throw new IllegalStateException();
        return new SurveyCheckpoint(java.util.Arrays.copyOf(result,count),java.util.List.copyOf(findings));
    }
    void resume(SurveyCheckpoint saved){
        if(!deep||total!=result.length||next!=0)throw new IllegalStateException();
        next=saved.codes().length;
        System.arraycopy(saved.codes(),0,result,0,next);
    }
    private int next;
    void fill(ServerLevel level) {
        while(pending.size()<32){
            int index=remaining.nextSetBit(next);
            if(index<0)return;
            int x=west+index%width,z=north+index/width;
            pending.addLast(new Read(x,z,level.getChunkSource().chunkMap.read(new ChunkPos(x,z))));
            next=index+1;
        }
    }

    Read poll() {
        var head=pending.peekFirst();
        return head!=null && head.future().isDone()?pending.removeFirst():null;
    }

    static int packed(long[] data,int bits,int index) {
        int per=64/bits;
        return (int)((data[index/per]>>>((index%per)*bits)) & ((1L<<bits)-1));
    }

    record Palette(String[] values,long[] data,int bits,boolean coarse) {
        static Palette read(CompoundTag section,String key,int minimum) {
            var states=section.getCompoundOrEmpty(key);
            var list=states.getListOrEmpty("palette");
            boolean biome=key.equals("biomes");
            int count=4096;
            if(list.isEmpty() || list.size()>count)throw new IllegalArgumentException("palette");
            int bits=Math.max(minimum,32-Integer.numberOfLeadingZeros(list.size()-1));
            long[] data=list.size()==1?null:states.getLongArray("data").orElseThrow();
            // Older biome containers use 4x4x4 cells. Native block-resolution palettes
            // use 16x16x16. Infer the stride only from an exact encoded length.
            boolean coarse=biome && data!=null && data.length==Math.ceilDiv(64,64/bits);
            if(coarse && list.size()>64)throw new IllegalArgumentException("biome palette");
            if(!coarse && data!=null && data.length!=Math.ceilDiv(count,64/bits))throw new IllegalArgumentException("palette data");
            String[] values=new String[list.size()];
            for(int i=0;i<values.length;i++){
                values[i]=list.get(i) instanceof CompoundTag c?c.getStringOr("id",c.getStringOr("","")):list.getStringOr(i,"");
            }
            return new Palette(values,data,bits,coarse);
        }
        String at(int column,int y) {
            int index=coarse?((y&15)>>2)*16+(column>>6)*4+((column&15)>>2):(y&15)*256+column;
            int i=data==null?0:packed(data,bits,index);
            return values[i];
        }
    }

    // Null means the sample passed. Structures and inventories have no blank-ocean expectation.
    String inspect(CompoundTag tag,int x,int z,boolean terrain) {
        if(tag.getIntOr("xPos",Integer.MIN_VALUE)!=x || tag.getIntOr("zPos",Integer.MIN_VALUE)!=z)return "Coordinates";
        if(!"minecraft:full".equals(tag.getStringOr("status","")))return "Incomplete";
        if(!tag.getBooleanOr("isLightOn",false))return "Unlit";
        var maps=tag.getCompoundOrEmpty("Heightmaps");
        long[] floor=null,surface=null;
        for(String key:new String[]{"OCEAN_FLOOR","WORLD_SURFACE","MOTION_BLOCKING","MOTION_BLOCKING_NO_LEAVES"}) {
            long[] values=maps.getLongArray(key).orElse(null);
            if(values==null || values.length!=37)return "Heightmap "+key;
            if(key.equals("OCEAN_FLOOR"))floor=values;
            if(key.equals("WORLD_SURFACE"))surface=values;
        }
        if(!terrain)return "Restricted";
        var structures=tag.getCompoundOrEmpty("structures");
        if(!tag.getListOrEmpty("block_entities").isEmpty() ||
            !structures.getCompoundOrEmpty("starts").isEmpty() ||
            !structures.getCompoundOrEmpty("References").isEmpty() ||
            !structures.getCompoundOrEmpty("references").isEmpty())return "Occupied";
        var sections=tag.getListOrEmpty("sections");
        CompoundTag[] levels=new CompoundTag[24];
        for(int i=0;i<sections.size();i++) {
            var section=sections.getCompoundOrEmpty(i);
            int index=section.getIntOr("Y",-100)+4;
            if(index<0||index>=24)continue;
            if(levels[index]!=null)return "Duplicate section";
            levels[index]=section;
        }
        for(var section:levels)if(section==null)return "Missing section";
        var base=Palette.read(levels[0],"block_states",4);
        var bottom=Palette.read(levels[6],"block_states",4);
        var top=Palette.read(levels[7],"block_states",4);
        var biome=Palette.read(levels[7],"biomes",1);
        for(int column=0;column<256;column++) {
            if(!deep && column!=0 && column!=119 && column!=136 && column!=255)continue;
            if(!base.at(column,-64).equals("minecraft:bedrock"))return "Base";
            if(!bottom.at(column,40).equals("minecraft:sand"))return "Floor";
            if(!biome.at(column,48).equals("minecraft:ocean"))return "Biome";
            if(packed(floor,9,column)!=105 || packed(surface,9,column)!=127)return "Height";
            for(int y=41;y<=62;y++) {
                switch((y<48?bottom:top).at(column,y)) {
                    case "minecraft:water","minecraft:seagrass","minecraft:tall_seagrass",
                         "minecraft:kelp","minecraft:kelp_plant","minecraft:bubble_column" -> {}
                    default -> {return "Water at "+y;}
                }
            }
        }
        return null;
    }
}
