package net.oceancanvas.v2.live;

import java.io.DataOutputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.DigestOutputStream;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Properties;
import java.util.Set;
import java.util.ArrayList;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkPyramid;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.LevelResource;
import net.oceancanvas.v2.CanvasGeometry;
import net.oceancanvas.v2.OceanSectionPlan;

public final class LiveOceanFixture implements ModInitializer {
    public static final OceanSectionPlan PLAN = new OceanSectionPlan(-64, 320, 40, 70);
    private static final int X = -32;
    private static final int Z = -32;
    // Experimental buffer. The independent exterior oracle remains mandatory.
    private static final int HYBRID_BUFFER = 4;
    private static final Set<ChunkPos> INSTALLED = ConcurrentHashMap.newKeySet();
    private static volatile Settings settings;
    private static volatile boolean hybridInteriorEnabled;

    private record Settings(String phase, int size, Path world, CanvasGeometry geometry) {}

    @Override
    public void onInitialize() {
        try {
            String phase = System.getProperty("oceancanvas.fixture", "");
            int size = Integer.getInteger("oceancanvas.fixture.size", 0);
            Path cwd = Path.of("").toRealPath();
            Path world = cwd.resolve("fixture-world");
            var properties = new Properties();
            try (var input = Files.newInputStream(cwd.resolve("server.properties"))) {
                properties.load(input);
            }
            require(Set.of("generate", "boundary", "hybrid", "hybrid-reference", "vanilla", "reopen").contains(phase),
                    "unknown fixture phase");
            require(Set.of(1, 4, 9, 16).contains(size), "unsupported fixture side");
            require(!phase.equals("hybrid") || size > 2 * HYBRID_BUFFER, "hybrid probe requires an interior");
            require(!phase.equals("boundary") || size <= 4, "boundary probe is limited to 16 chunks");
            require(Files.readString(cwd.resolve(".oceancanvas-disposable")).strip().equals("OceanCanvas V2"),
                    "disposable directory marker required");
            require("fixture-world".equals(properties.getProperty("level-name"))
                    && "false".equals(properties.getProperty("generate-structures")), "unsafe server properties");
            require(!Files.isSymbolicLink(world), "fixture world cannot be a symlink");
            require(phase.equals("reopen") ? Files.isRegularFile(world.resolve("level.dat"))
                    : Files.notExists(world.resolve("level.dat")), "unexpected existing world state");
            settings = new Settings(phase, size, world,
                    new CanvasGeometry(X * 16, Z * 16, (X + size) * 16, (Z + size) * 16));
            ServerLifecycleEvents.SERVER_STARTED.register(LiveOceanFixture::run);
        } catch (Exception e) {
            throw new IllegalStateException("Invalid OceanCanvas disposable fixture", e);
        }
    }

    public static CanvasGeometry geometry() {
        return settings.geometry();
    }

    public static boolean usesNativeTerrain(ServerLevel level, ChunkPos pos) {
        var config = settings;
        return config != null && level.dimension() == Level.OVERWORLD && usesNativeTerrain(config, pos)
                && (!config.phase().equals("hybrid") || hybridInteriorEnabled)
                && level.getServer().getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize().equals(config.world());
    }

    private static boolean usesNativeTerrain(Settings config, ChunkPos pos) {
        int buffer = switch (config.phase()) {
            case "generate" -> 0;
            case "hybrid" -> HYBRID_BUFFER;
            default -> config.size();
        };
        return pos.x() >= X + buffer && pos.x() < X + config.size() - buffer
                && pos.z() >= Z + buffer && pos.z() < Z + config.size() - buffer;
    }

    public static void recordInstallation(ChunkPos pos) {
        require(INSTALLED.add(pos), "duplicate native installation " + pos);
    }

    public static void requireInstallation(ChunkPos pos) {
        require(INSTALLED.contains(pos), "missing native noise installation " + pos);
    }

    private static void run(MinecraftServer server) {
        try {
            var config = settings;
            require(server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize().equals(config.world()),
                    "unexpected world path");
            var world = server.overworld();
            var chunks = new LevelChunk[config.size() + 2][config.size() + 2];
            boolean hybridOrder = config.phase().equals("hybrid") || config.phase().equals("hybrid-reference");
            boolean reference = config.phase().equals("vanilla") || config.phase().equals("hybrid-reference");
            var hex = HexFormat.of();
            long start = System.nanoTime();
            String exteriorAtBarrier = null;
            if (hybridOrder) {
                completeExteriorFeatures(world, config.size());
                for (int z = 0; z < chunks.length; z++) {
                    for (int x = 0; x < chunks.length; x++) {
                        if (x == 0 || z == 0 || x == chunks.length - 1 || z == chunks.length - 1) {
                            chunks[z][x] = world.getChunk(X + x - 1, Z + z - 1);
                        }
                    }
                }
                exteriorAtBarrier = hex.formatHex(digestExterior(world, chunks));
                hybridInteriorEnabled = config.phase().equals("hybrid");
            }
            for (int z = 0; z < chunks.length; z++) {
                for (int x = 0; x < chunks.length; x++) {
                    if (chunks[z][x] == null) chunks[z][x] = world.getChunk(X + x - 1, Z + z - 1);
                }
            }
            long generationMillis = (System.nanoTime() - start) / 1_000_000;
            String beforePaint = null;
            int discardedBlockEntities = 0;
            boolean paint = config.phase().equals("boundary") || config.phase().equals("hybrid");
            if (paint || reference) {
                // Complete generation and flush both candidate and reference before sampling.
                require(server.saveEverything(false, true, true), "generation flush did not save world");
            }
            if (paint) {
                beforePaint = hex.formatHex(digestExterior(world, chunks));
                var boundary = new ArrayList<LevelChunk>();
                for (var row : chunks) {
                    for (var chunk : row) {
                        if (inside(chunk) && !usesNativeTerrain(config, chunk.getPos())) {
                            var blockEntities = chunk.getBlockEntitiesPos();
                            if (!config.phase().equals("hybrid")) {
                                require(blockEntities.isEmpty(), "boundary probe cannot paint block entities at " + chunk.getPos());
                            }
                            for (var pos : blockEntities) {
                                require(ChunkPos.containing(pos).equals(chunk.getPos())
                                        && pos.getY() >= PLAN.minY() && pos.getY() < PLAN.maxYExclusive()
                                        && chunk.getBlockState(pos).hasBlockEntity(), "unexpected block entity at " + pos);
                            }
                            discardedBlockEntities += blockEntities.size();
                            boundary.add(chunk);
                        }
                    }
                }
                var light = world.getChunkSource().getLightEngine();
                for (var chunk : boundary) {
                    // Only the fresh disposable hybrid world can contain generated block entities here.
                    // Materialize pending NBT before state replacement so it cannot survive the paint.
                    for (var pos : chunk.getBlockEntitiesPos()) chunk.getBlockEntity(pos);
                    paintBoundaryChunk(world, chunk);
                }
                var pendingLight = boundary.stream()
                        .map(chunk -> light.waitForPendingTasks(chunk.getPos().x(), chunk.getPos().z()))
                        .toArray(CompletableFuture<?>[]::new);
                var lightReady = CompletableFuture.allOf(pendingLight).orTimeout(30, TimeUnit.SECONDS);
                server.managedBlock(() -> {
                    light.tryScheduleUpdate();
                    return lightReady.isDone();
                });
                lightReady.join();
            }
            var canvas = MessageDigest.getInstance("SHA-256");
            var exterior = MessageDigest.getInstance("SHA-256");
            var biomes = MessageDigest.getInstance("SHA-256");
            for (var row : chunks) {
                for (var chunk : row) {
                    boolean inside = inside(chunk);
                    verifyChunk(world, chunk, inside && !reference,
                            inside ? canvas : exterior, biomes);
                }
            }
            int nativeSide = switch (config.phase()) {
                case "generate" -> config.size();
                case "hybrid" -> config.size() - 2 * HYBRID_BUFFER;
                default -> 0;
            };
            require(INSTALLED.size() == nativeSide * nativeSide,
                    "incorrect native installation count: " + INSTALLED.size());
            long beforeSave = System.nanoTime();
            require(server.saveEverything(false, true, true), "flush did not save world");
            long saveMillis = (System.nanoTime() - beforeSave) / 1_000_000;
            Files.writeString(Path.of(config.phase() + ".result"),
                    "canvas=" + hex.formatHex(canvas.digest()) + "\nexterior=" + hex.formatHex(exterior.digest())
                    + "\nbiomes=" + hex.formatHex(biomes.digest()) + "\nchunkRequestMillis=" + generationMillis
                    + "\nflushMillis=" + saveMillis + "\ninstalled=" + INSTALLED.size() + "\n"
                    + "discardedBlockEntities=" + discardedBlockEntities + "\n"
                    + (exteriorAtBarrier == null ? "" : "exteriorAtBarrier=" + exteriorAtBarrier + "\n")
                    + (beforePaint == null ? "" : "exteriorBeforePaint=" + beforePaint + "\n"));
        } catch (Exception | AssertionError e) {
            throw new IllegalStateException("OceanCanvas live fixture failed", e);
        } finally {
            server.halt(false);
        }
    }

    private static void completeExteriorFeatures(ServerLevel world, int size) {
        var generation = ChunkPyramid.GENERATION_PYRAMID;
        int writeRadius = generation.getStepTo(ChunkStatus.FEATURES).blockStateWriteRadius();
        require(writeRadius == 1 && generation.getStepTo(ChunkStatus.FULL)
                .getAccumulatedRadiusOf(ChunkStatus.FEATURES) == writeRadius,
                "unexpected exterior feature dependencies");
        // A FULL request can schedule several neighboring FEATURES tasks in variable order.
        // Complete each center that can write into the exterior ring before requesting FULL.
        for (int z = -1 - writeRadius; z <= size + writeRadius; z++) {
            for (int x = -1 - writeRadius; x <= size + writeRadius; x++) {
                if (x >= writeRadius && x < size - writeRadius && z >= writeRadius && z < size - writeRadius) {
                    continue;
                }
                var chunk = world.getChunk(X + x, Z + z, ChunkStatus.FEATURES);
                require(chunk.getPersistedStatus().isOrAfter(ChunkStatus.FEATURES),
                        "incomplete exterior feature center " + chunk.getPos());
            }
        }
    }

    private static byte[] digestExterior(ServerLevel world, LevelChunk[][] chunks) throws Exception {
        var terrain = MessageDigest.getInstance("SHA-256");
        var biomes = MessageDigest.getInstance("SHA-256");
        for (var row : chunks) {
            for (var chunk : row) {
                if (chunk != null && !inside(chunk)) verifyChunk(world, chunk, false, terrain, biomes);
            }
        }
        return terrain.digest();
    }

    private static boolean inside(LevelChunk chunk) {
        return geometry().coverage(chunk.getPos().x(), chunk.getPos().z()) == CanvasGeometry.Coverage.FULL;
    }

    private static void paintBoundaryChunk(ServerLevel world, LevelChunk chunk) {
        var pos = new BlockPos.MutableBlockPos();
        for (int y = PLAN.minY(); y < PLAN.maxYExclusive(); y++) {
            var target = switch (PLAN.at(y)) {
                case BEDROCK -> Blocks.BEDROCK;
                case STONE -> Blocks.STONE;
                case FLOOR -> Blocks.SAND;
                case WATER -> Blocks.WATER;
                case AIR -> Blocks.AIR;
            };
            for (int z = 0; z < 16; z++) {
                for (int x = 0; x < 16; x++) {
                    pos.set(chunk.getPos().getMinBlockX() + x, y, chunk.getPos().getMinBlockZ() + z);
                    if (chunk.getBlockState(pos) != target.defaultBlockState()) {
                        require(world.setBlock(pos, target.defaultBlockState(),
                                Block.UPDATE_SKIP_ALL_SIDEEFFECTS),
                                "boundary write failed at " + pos);
                    }
                }
            }
        }
    }

    private static void verifyChunk(ServerLevel world, LevelChunk chunk, boolean ocean,
            MessageDigest terrain, MessageDigest biomes) throws Exception {
        require(chunk.getPersistedStatus() == ChunkStatus.FULL && chunk.isLightCorrect(),
                "chunk not fully generated and lit " + chunk.getPos());
        require(chunk.getAllStarts().isEmpty() && chunk.getAllReferences().isEmpty(),
                "structure generation must be disabled");
        if (ocean) require(chunk.getBlockEntitiesPos().isEmpty(), "block entity remains in ocean " + chunk.getPos());
        var baseX = chunk.getPos().getMinBlockX();
        var baseZ = chunk.getPos().getMinBlockZ();
        var pos = new BlockPos.MutableBlockPos();
        var blocks = new DataOutputStream(new DigestOutputStream(OutputStream.nullOutputStream(), terrain));
        var biomeData = new DataOutputStream(new DigestOutputStream(OutputStream.nullOutputStream(), biomes));
        for (int y = chunk.getMinY(); y <= chunk.getMaxY(); y++) {
            var expected = y == -64 ? Blocks.BEDROCK : y < 40 ? Blocks.STONE :
                    y == 40 ? Blocks.SAND : y <= 70 ? Blocks.WATER : Blocks.AIR;
            for (int z = 0; z < 16; z++) {
                for (int x = 0; x < 16; x++) {
                    pos.set(baseX + x, y, baseZ + z);
                    var state = chunk.getBlockState(pos);
                    if (ocean && (state != expected.defaultBlockState()
                            || chunk.getFluidState(pos) != expected.defaultBlockState().getFluidState())) {
                        throw new AssertionError("terrain mismatch at " + pos + ": " + state);
                    }
                    blocks.writeInt(Block.getId(state));
                    if ((x | y | z) % 4 == 0) {
                        biomeData.writeUTF(chunk.getNoiseBiome(x / 4, y / 4, z / 4)
                                .unwrapKey().orElseThrow().identifier().toString());
                    }
                }
            }
        }
        for (var type : Heightmap.Types.values()) {
            if (!type.keepAfterWorldgen()) continue;
            require(chunk.hasPrimedHeightmap(type), "missing live heightmap " + type);
            for (int z = 0; z < 16; z++) {
                for (int x = 0; x < 16; x++) {
                    int height = chunk.getHeight(type, x, z);
                    if (ocean) require(height == (type == Heightmap.Types.OCEAN_FLOOR ? 40 : 70),
                            "incorrect live heightmap " + type + " at " + chunk.getPos());
                    blocks.writeInt(height);
                }
            }
        }
        if (ocean) {
            var light = world.getChunkSource().getLightEngine();
            require(light.getLayerListener(LightLayer.SKY).getLightValue(pos.set(baseX + 8, 74, baseZ + 8)) == 15,
                    "no open sky light above ocean");
            require(light.getLayerListener(LightLayer.SKY).getLightValue(pos.set(baseX + 8, 50, baseZ + 8)) < 15,
                    "ocean water did not attenuate sky light");
            require(light.getLayerListener(LightLayer.BLOCK).getLightValue(pos.set(baseX + 8, 50, baseZ + 8)) == 0,
                    "unexpected block light inside ocean");
        }
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
