package net.oceancanvas.mod.server;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.oceancanvas.core.restore.RestoreWritePolicy;

public final class RestorePlacementFixture {
    public static void verify() {
        int base = RestoreWritePolicy.EXACT_SNAPSHOT_FLAGS;
        for (Block block : new Block[]{Blocks.CARVED_PUMPKIN, Blocks.JACK_O_LANTERN,
                Blocks.WATER, Blocks.LAVA, Blocks.SAND}) {
            if (SingleChunkWorldPorts.snapshotFlags(block.defaultBlockState()) != (base | Block.UPDATE_SKIP_ON_PLACE))
                throw new AssertionError(block);
        }
        if (SingleChunkWorldPorts.snapshotFlags(Blocks.STONE.defaultBlockState()) != base)
            throw new AssertionError("Unexpected ordinary restore flags");
        System.out.println("RestorePlacementFixture PASS");
    }
}
