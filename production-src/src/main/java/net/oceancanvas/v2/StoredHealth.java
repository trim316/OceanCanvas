package net.oceancanvas.v2;

import java.util.ArrayDeque;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;

/** Read only. Reads use the server's own IO queue, never region files or chunk tickets. */
final class StoredHealth {
    record Read(int x, int z, CompletableFuture<Optional<CompoundTag>> future) {}
    private final ArrayDeque<Read> pending = new ArrayDeque<>();
    private final int west, north, width;
    final int total;
    private int sent;

    StoredHealth(CanvasGeometry area) {
        west=area.minX()>>4;
        north=area.minZ()>>4;
        width=((area.maxXExclusive()-1)>>4)-west+1;
        total=Math.multiplyExact(width,((area.maxZExclusive()-1)>>4)-north+1);
    }

    void fill(ServerLevel level) {
        while(sent<total && pending.size()<32) {
            int x=west+sent%width, z=north+sent/width;
            pending.addLast(new Read(x,z,level.getChunkSource().chunkMap.read(new ChunkPos(x,z))));
            sent++;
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

    private record Palette(ListTag values,long[] data,int bits,boolean biome) {
        static Palette read(CompoundTag section,String key,int minimum) {
            var states=section.getCompoundOrEmpty(key);
            var list=states.getListOrEmpty("palette");
            boolean biome=key.equals("biomes");
            int count=biome?64:4096;
            if(list.isEmpty() || list.size()>count)throw new IllegalArgumentException("palette");
            int bits=Math.max(minimum,32-Integer.numberOfLeadingZeros(list.size()-1));
            long[] data=list.size()==1?null:states.getLongArray("data").orElseThrow();
            if(data!=null && data.length!=Math.ceilDiv(count,64/bits))throw new IllegalArgumentException("palette data");
            return new Palette(list,data,bits,biome);
        }
        String at(int column,int y) {
            int index=biome?((y&15)>>2)*16+(column>>6)*4+((column&15)>>2):(y&15)*256+column;
            int i=data==null?0:packed(data,bits,index);
            if(i>=values.size())throw new IllegalArgumentException("palette index");
            if(values.get(i) instanceof CompoundTag c)return c.getStringOr("id",c.getStringOr("",""));
            return values.getStringOr(i,"");
        }
    }

    // Null means the sample passed. Structures and inventories have no blank-ocean expectation.
    static String inspect(CompoundTag tag,int x,int z,boolean terrain) {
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
        for(int column:new int[]{0,119,136,255}) {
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
