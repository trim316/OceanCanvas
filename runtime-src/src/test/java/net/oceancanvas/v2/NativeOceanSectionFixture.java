package net.oceancanvas.v2;

import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.*;
import net.oceancanvas.v2.nativegen.NativeOceanSection;

/** Runtime fixture: caller must supply bootstrapped Minecraft palettes and distinct materials.
 * Main initializes vanilla registries without opening a world.
 */
public final class NativeOceanSectionFixture {
    private NativeOceanSectionFixture() {}

    public static void main(String[] args) {
        net.minecraft.SharedConstants.tryDetectVersion();
        net.minecraft.server.Bootstrap.bootStrap();
        // Since 26.4 the heightmap predicates depend on vanilla block tags.
        try (var resources = new net.minecraft.server.packs.resources.MultiPackResourceManager(
                net.minecraft.server.packs.PackType.SERVER_DATA,
                java.util.List.of(net.minecraft.server.packs.repository.ServerPacksSource.createVanillaPackSource().fullResources()))) {
            var registries = net.minecraft.core.RegistryAccess.fromRegistryOfRegistries(
                    net.minecraft.core.registries.BuiltInRegistries.REGISTRY);
            net.minecraft.tags.TagLoader.loadTagsForExistingRegistries(resources, registries)
                    .forEach(tags -> tags.apply());
        }
        net.oceancanvas.mod.server.RestorePlacementFixture.verify();
        var lookup = net.minecraft.data.registries.VanillaRegistries.createWorldLookup();
        var ocean = lookup.lookupOrThrow(net.minecraft.core.registries.Registries.BIOME)
                .getOrThrow(net.minecraft.world.level.biome.Biomes.OCEAN);
        var biomeIds = new net.minecraft.core.IdMapper<Holder<Biome>>();
        biomeIds.add(ocean);
        var biomes = new PalettedContainer<Holder<Biome>>(ocean, Strategy.createForBiomes(biomeIds));
        verify(Strategy.createForBlockStates(net.minecraft.world.level.block.Block.BLOCK_STATE_REGISTRY), biomes,
                net.minecraft.world.level.block.Blocks.BEDROCK.defaultBlockState(),
                net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(),
                net.minecraft.world.level.block.Blocks.SAND.defaultBlockState(),
                net.minecraft.world.level.block.Blocks.WATER.defaultBlockState(),
                net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
        System.out.println("NativeOceanSectionFixture PASS");
    }

    public static void verify(Strategy<BlockState> strategy,
            PalettedContainerRO<Holder<Biome>> biomes,
            BlockState bedrock, BlockState stone, BlockState floor,
            BlockState water, BlockState air) {
        BlockState[] materials = {bedrock, stone, floor, water, air};
        for (int i = 0; i < materials.length; i++)
            for (int j = 0; j < i; j++)
                require(materials[i] != materials[j], "fixture materials must differ");
        require(air.isAir() && !water.getFluidState().isEmpty(), "fixture air/water invalid");
        var plan = new OceanSectionPlan(-64, 320, 40, 70);
        var geometry = new CanvasGeometry(-16, -16, 17, 17);
        var column = net.oceancanvas.v2.nativegen.NativeOceanChunk.build(geometry, -1, -1,
                true, false, plan, strategy, biomes, bedrock, stone, floor, water, air);
        require(column.length == 24, "column section count");
        for (int i = 0; i < column.length; i++) {
            for (int y = 0; y < 16; y++) {
                int wy = -64 + i * 16 + y;
                var expected = wy == -64 ? bedrock : wy < 40 ? stone :
                        wy == 40 ? floor : wy <= 70 ? water : air;
                for (int z = 0; z < 16; z++)
                    for (int x = 0; x < 16; x++)
                        require(column[i].getBlockState(x,y,z) == expected, "column block mismatch");
            }
        }
        for (int[] denied : new int[][]{{1,0,1,0},{2,0,1,0},{0,0,0,0},{0,0,1,1}}) {
            try {
                net.oceancanvas.v2.nativegen.NativeOceanChunk.build(geometry, denied[0], denied[1],
                    denied[2] == 1, denied[3] == 1, plan, strategy, biomes,
                    bedrock, stone, floor, water, air);
                throw new AssertionError("inadmissible column accepted");
            } catch (IllegalArgumentException expected) {}
        }
        System.out.println("NativeOceanChunk column and admission PASS");
        // The constructor accepts a complete section array. This fixture never
        // serializes palettes: codecs are deliberately absent, not production defaults.
        var biomeIds = new net.minecraft.core.IdMapper<Holder<Biome>>();
        var ocean = column[0].getBiome(0, 0, 0);
        biomeIds.add(ocean);
        var factory = new PalettedContainerFactory(strategy, air, null,
                ocean, Strategy.createForBiomes(biomeIds), null, Strategy.createForNoiseBiomes(biomeIds), null);
        var proto = new ProtoChunk(new net.minecraft.world.level.ChunkPos(-1, -1),
                UpgradeData.EMPTY, column,
                new net.minecraft.world.ticks.ProtoChunkTicks<>(),
                new net.minecraft.world.ticks.ProtoChunkTicks<>(),
                net.minecraft.world.level.LevelHeightAccessor.create(-64, 384),
                factory, null);
        var pos = new net.minecraft.core.BlockPos.MutableBlockPos();
        for (int y = -64; y < 320; y++) {
            var expected = y == -64 ? bedrock : y < 40 ? stone :
                    y == 40 ? floor : y <= 70 ? water : air;
            for (int z = -16; z < 0; z++)
                for (int x = -16; x < 0; x++) {
                    pos.set(x, y, z);
                    require(proto.getBlockState(pos) == expected, "ProtoChunk block mismatch");
                    require(proto.getFluidState(pos) == expected.getFluidState(),
                            "ProtoChunk fluid mismatch");
                }
        }
        require(proto.getPersistedStatus() == net.minecraft.world.level.chunk.status.ChunkStatus.EMPTY,
                "detached constructor must not advance generation status");
        System.out.println("Detached ProtoChunk block/fluid regression PASS");
        // Explicitly prime all native maps before querying: getHeight lazily primes
        // missing maps, which would otherwise hide an initialization regression.
        var types = java.util.EnumSet.allOf(net.minecraft.world.level.levelgen.Heightmap.Types.class);
        long start = System.nanoTime();
        net.minecraft.world.level.levelgen.Heightmap.primeHeightmaps(proto, types);
        long primeNanos = System.nanoTime() - start;
        for (var type : types) {
            require(proto.hasPrimedHeightmap(type), "missing heightmap " + type);
            int expectedTop = switch (type) {
                case OCEAN_FLOOR, OCEAN_FLOOR_WG -> 40;
                case WORLD_SURFACE, WORLD_SURFACE_WG, MOTION_BLOCKING, MOTION_BLOCKING_NO_LEAVES -> 70;
            };
            var map = proto.getOrCreateHeightmapUnprimed(type);
            for (int z = 0; z < 16; z++)
                for (int x = 0; x < 16; x++) {
                    require(map.getFirstAvailable(x, z) == expectedTop + 1,
                            "first available mismatch " + type);
                    require(proto.getHeight(type, x - 16, z - 16) == expectedTop,
                            "negative coordinate height mismatch " + type);
                }
            // Exercise the native packed representation, not a custom encoder.
            long[] packed = map.getRawData().clone();
            proto.setHeightmap(type, packed);
            require(java.util.Arrays.equals(packed,
                    proto.getOrCreateHeightmapUnprimed(type).getRawData()),
                    "heightmap packed data mismatch " + type);
        }
        require(proto.getPersistedStatus() == net.minecraft.world.level.chunk.status.ChunkStatus.EMPTY,
                "heightmap priming must not advance generation status");
        System.out.println("Detached ProtoChunk heightmaps PASS; prime ns=" + primeNanos);

        // Bottom bedrock, solid stone, mixed floor, solid water, mixed surface, air.
        for (int bottom : new int[]{-64, -48, 32, 48, 64, 80}) {
            var actual = NativeOceanSection.build(plan, bottom, strategy, biomes,
                    bedrock, stone, floor, water, air);
            var reference = new LevelChunkSection(new PalettedContainer<BlockState>(air, strategy), biomes);
            int wet = 0;
            for (int y = 0; y < 16; y++) {
                int worldY = bottom + y;
                // Independent oracle: deliberately does not use plan.at or section.
                var expected = worldY == -64 ? bedrock : worldY < 40 ? stone :
                        worldY == 40 ? floor : worldY <= 70 ? water : air;
                for (int z = 0; z < 16; z++)
                    for (int x = 0; x < 16; x++) {
                        reference.setBlockState(x, y, z, expected);
                        require(actual.getBlockState(x, y, z) == expected,
                                "block mismatch at " + x + "," + worldY + "," + z);
                        require(actual.getFluidState(x, y, z) == expected.getFluidState(),
                                "fluid mismatch at " + x + "," + worldY + "," + z);
                        if (!actual.getFluidState(x, y, z).isEmpty()) wet++;
                    }
            }
            reference.recalcBlockCounts();
            int expectedWet = Math.max(0, Math.min(bottom + 15, 70) - Math.max(bottom, 41) + 1) * 256;
            require(wet == expectedWet, "fluid occupancy mismatch at " + bottom);
            require(actual.hasOnlyAir() == reference.hasOnlyAir(), "air count flag mismatch");
            require(actual.isRandomlyTickingBlocks() == reference.isRandomlyTickingBlocks(), "block tick flag mismatch");
            require(actual.isRandomlyTickingFluids() == reference.isRandomlyTickingFluids(), "fluid tick flag mismatch");
            for (int y = 0; y < 16; y++)
                for (int z = 0; z < 16; z++)
                    for (int x = 0; x < 16; x++)
                        require(actual.getBiome(x, y, z).equals(reference.getBiome(x, y, z)),
                                "biome mismatch at " + x + "," + y + "," + z);
        }
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
