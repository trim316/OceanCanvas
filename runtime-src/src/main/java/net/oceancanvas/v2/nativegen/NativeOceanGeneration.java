package net.oceancanvas.v2.nativegen;

import java.util.EnumSet;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.Strategy;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.oceancanvas.v2.CanvasGeometry;
import net.oceancanvas.v2.OceanSectionPlan;

/** Minecraft 26.2 noise-stage adapter. The caller owns the generation task. */
public final class NativeOceanGeneration {
    private static final EnumSet<Heightmap.Types> NOISE_MAPS =
            EnumSet.of(Heightmap.Types.OCEAN_FLOOR_WG, Heightmap.Types.WORLD_SURFACE_WG);

    private NativeOceanGeneration() {}

    public static boolean install(ChunkAccess chunk, CanvasGeometry geometry, OceanSectionPlan plan,
            boolean provenUngenerated, boolean protectedChunk) {
        var pos = chunk.getPos();
        if (!geometry.permitsDirectGeneration(pos.x(), pos.z(), provenUngenerated, protectedChunk)
                || !(chunk instanceof ProtoChunk) || chunk.getPersistedStatus() != ChunkStatus.BIOMES
                || chunk.isUpgrading() || chunk.getBlendingData() != null
                || chunk.getMinY() != plan.minY() || chunk.getMaxY() + 1 != plan.maxYExclusive()) {
            return false;
        }
        var sections = chunk.getSections();
        for (var section : sections) {
            if (!section.hasOnlyAir()) return false;
        }
        replaceSections(chunk, plan);
        Heightmap.primeHeightmaps(chunk, NOISE_MAPS);
        return true;
    }

    public static void replaceSections(ChunkAccess chunk, OceanSectionPlan plan) {
        var sections = chunk.getSections();
        var strategy = Strategy.createForBlockStates(Block.BLOCK_STATE_REGISTRY);
        var generated = new LevelChunkSection[sections.length];
        for (int i = 0; i < sections.length; i++) {
            generated[i] = NativeOceanSection.build(plan, plan.minY() + 16 * i, strategy,
                    sections[i].getBiomes(), Blocks.BEDROCK.defaultBlockState(), Blocks.STONE.defaultBlockState(),
                    Blocks.SAND.defaultBlockState(), Blocks.WATER.defaultBlockState(), Blocks.AIR.defaultBlockState());
        }
        System.arraycopy(generated, 0, sections, 0, sections.length);
    }
}
