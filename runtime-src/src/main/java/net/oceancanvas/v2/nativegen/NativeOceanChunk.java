package net.oceancanvas.v2.nativegen;

import java.util.Objects;
import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.*;
import net.oceancanvas.v2.CanvasGeometry;
import net.oceancanvas.v2.OceanSectionPlan;

/** Builds a complete detached column. Caller must prove admission and own installation.
 * No live chunk mutation, generation status advancement or persistence occurs here. */
public final class NativeOceanChunk {
    private NativeOceanChunk() {}
    public static LevelChunkSection[] build(CanvasGeometry geometry, int chunkX, int chunkZ,
            boolean provenUngenerated, boolean protectedChunk, OceanSectionPlan plan,
            Strategy<BlockState> strategy, PalettedContainerRO<Holder<Biome>> biomes,
            BlockState bedrock, BlockState stone, BlockState floor, BlockState water, BlockState air) {
        Objects.requireNonNull(geometry);
        if (!geometry.permitsDirectGeneration(chunkX, chunkZ, provenUngenerated, protectedChunk))
            throw new IllegalArgumentException("Chunk not admitted for direct generation");
        Objects.requireNonNull(plan);
        long count = ((long)plan.maxYExclusive() - plan.minY()) / 16;
        // Bound allocation to supported Minecraft vertical dimensions; fail closed.
        if (count > 256) throw new IllegalArgumentException("Unsupported vertical extent");
        var sections = new LevelChunkSection[(int)count];
        for (int i = 0; i < sections.length; i++) {
            int bottomY = Math.toIntExact((long)plan.minY() + 16L*i);
            sections[i] = NativeOceanSection.build(plan, bottomY, strategy, biomes,
                bedrock, stone, floor, water, air);
        }
        return sections;
    }
}
