package net.oceancanvas.v2.nativegen;

import java.util.Objects;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.core.Holder;
import net.minecraft.world.level.chunk.*;
import net.oceancanvas.v2.OceanSectionPlan;

/** Detached feasibility kernel only. Never installs sections or advances chunk status. */
public final class NativeOceanSection {
    private NativeOceanSection() {}
    public static LevelChunkSection build(OceanSectionPlan plan, int bottomY,
            Strategy<BlockState> strategy, PalettedContainerRO<Holder<Biome>> biomes,
            BlockState bedrock, BlockState stone, BlockState floor, BlockState water, BlockState air) {
        var kind = plan.section(bottomY);
        BlockState[] materials = {bedrock, stone, floor, water, air};
        for (var state : materials) Objects.requireNonNull(state);
        Objects.requireNonNull(strategy);
        Objects.requireNonNull(biomes);
        var first = materials[plan.at(bottomY).ordinal()];
        var states = new PalettedContainer<BlockState>(first, strategy);
        var section = new LevelChunkSection(states, biomes);
        if (kind == OceanSectionPlan.Section.MIXED) {
            for (int y = 1; y < 16; y++) {
                var state = materials[plan.at(bottomY + y).ordinal()];
                if (state == first) continue;
                for (int z = 0; z < 16; z++)
                    for (int x = 0; x < 16; x++)
                        section.setBlockState(x, y, z, state);
            }
        }
        section.recalcBlockCounts();
        return section;
    }
}
