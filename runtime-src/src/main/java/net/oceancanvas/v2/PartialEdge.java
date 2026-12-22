package net.oceancanvas.v2;

import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ProtoChunk;

/** Mask only the requested columns after decoration and before the light engine runs. */
final class PartialEdge {
    private PartialEdge() {}

    static void apply(ServerLevel level,ProtoChunk chunk,CanvasGeometry area,OceanSectionPlan plan) {
        var cp=chunk.getPos();
        for(var pos:Set.copyOf(chunk.getBlockEntitiesPos()))
            if(area.contains(pos.getX(),pos.getZ())) chunk.removeBlockEntity(pos);
        chunk.getEntities().removeIf(tag -> {
            var pos=tag.getListOrEmpty("Pos");
            if(pos.size()!=3) return false;
            return area.contains((int)Math.floor(pos.getDoubleOr(0,Double.MAX_VALUE)),
                                 (int)Math.floor(pos.getDoubleOr(2,Double.MAX_VALUE)));
        });
        for(var list:chunk.getPostProcessing()) {
            if(list==null) continue;
            var it=list.iterator();
            while(it.hasNext()) {
                BlockPos pos=ProtoChunk.unpackOffsetCoordinates(it.nextShort(),0,cp);
                if(area.contains(pos.getX(),pos.getZ())) it.remove();
            }
        }
        int bx=cp.getMinBlockX(), bz=cp.getMinBlockZ();
        for(int i=0;i<chunk.getSections().length;i++) {
            var section=chunk.getSection(i);
            int bottom=chunk.getSectionYFromSectionIndex(i)*16;
            for(int y=0;y<16;y++) {
                var state=switch(plan.at(bottom+y)) {
                    case AIR -> Blocks.AIR;
                    case FLOOR -> Blocks.SAND;
                    case BEDROCK -> Blocks.BEDROCK;
                    case WATER -> Blocks.WATER;
                    case STONE -> Blocks.STONE;
                };
                for(int x=0;x<16;x++) for(int z=0;z<16;z++)
                    if(area.contains(bx+x,bz+z)) section.setBlockState(x,y,z,state.defaultBlockState(),false);
            }
            section.recalcBlockCounts();
        }
        // 26.4 resolves biomes at block positions.
        var ocean=level.registryAccess().lookupOrThrow(Registries.BIOME).getOrThrow(Biomes.OCEAN);
        chunk.fillBiomes((x,y,z)->area.contains(x,z)
            ? ocean : chunk.getBiome(x,y,z));
    }
}
