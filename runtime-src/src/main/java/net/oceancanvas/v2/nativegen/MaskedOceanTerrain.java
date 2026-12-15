package net.oceancanvas.v2.nativegen;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.oceancanvas.v2.CanvasGeometry;
import net.oceancanvas.v2.OceanSectionPlan;
import net.oceancanvas.v2.operation.CanvasProtection;

/** Server-thread terrain writer for admitted, fully generated chunks. */
public final class MaskedOceanTerrain {
    private MaskedOceanTerrain() {}

    /** Automatic writes refuse an entire selection when it intersects a protected canvas. */
    public static boolean paintUnprotected(ServerLevel world, LevelChunk chunk, CanvasGeometry geometry,
            OceanSectionPlan plan, CanvasProtection protection) {
        if (protection.overlaps(world.dimension().identifier().toString(), geometry)) return false;
        paint(world, chunk, geometry, plan);
        return true;
    }

    /** Caller owns operation admission, chunk lifetime, light completion, and durable save. */
    public static void paint(ServerLevel world, LevelChunk chunk, CanvasGeometry geometry, OceanSectionPlan plan) {
        if (!world.getServer().isSameThread()) throw new IllegalStateException("Terrain writes require the server thread");
        var chunkPos = chunk.getPos();
        if (world.getChunkSource().getChunkNow(chunkPos.x(), chunkPos.z()) != chunk
                || chunk.getPersistedStatus() != ChunkStatus.FULL
                || chunk.getMinY() != plan.minY() || (long) chunk.getMaxY() + 1 != plan.maxYExclusive()) {
            throw new IllegalArgumentException("Chunk is not ready for masked terrain writes: " + chunkPos);
        }

        int minX = Math.max(geometry.minX(), chunkPos.getMinBlockX());
        int minZ = Math.max(geometry.minZ(), chunkPos.getMinBlockZ());
        int maxX = (int) Math.min(geometry.maxXExclusive(), (long) chunkPos.getMinBlockX() + 16);
        int maxZ = (int) Math.min(geometry.maxZExclusive(), (long) chunkPos.getMinBlockZ() + 16);
        if (minX >= maxX || minZ >= maxZ) throw new IllegalArgumentException("Chunk is outside the canvas: " + chunkPos);
        for (var pos : chunk.getBlockEntitiesPos()) {
            if (geometry.contains(pos.getX(), pos.getZ())) {
                throw new IllegalStateException("Block entity must be handled before terrain writes: " + pos);
            }
        }

        var pos = new BlockPos.MutableBlockPos();
        for (int y = plan.minY(); y < plan.maxYExclusive(); y++) {
            var target = switch (plan.at(y)) {
                case BEDROCK -> Blocks.BEDROCK;
                case STONE -> Blocks.STONE;
                case FLOOR -> Blocks.SAND;
                case WATER -> Blocks.WATER;
                case AIR -> Blocks.AIR;
            };
            var state = target.defaultBlockState();
            for (int z = minZ; z < maxZ; z++) {
                for (int x = minX; x < maxX; x++) {
                    pos.set(x, y, z);
                    if (chunk.getBlockState(pos) != state && !world.setBlock(pos, state, Block.UPDATE_SKIP_ALL_SIDEEFFECTS)) {
                        throw new IllegalStateException("Masked terrain write failed at " + pos);
                    }
                }
            }
        }
    }
}
