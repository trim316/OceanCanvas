package net.oceancanvas.v2.live;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import com.mojang.authlib.GameProfile;
import java.io.DataOutputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.DigestOutputStream;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Properties;
import java.util.Set;
import java.util.UUID;
import java.util.ArrayList;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.SharedConstants;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionSet;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkPyramid;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import net.oceancanvas.v2.CanvasGeometry;
import net.oceancanvas.v2.OceanSectionPlan;
import net.oceancanvas.v2.nativegen.MaskedOceanTerrain;
import net.oceancanvas.v2.operation.CanvasCreationCheckpoint;
import net.oceancanvas.v2.operation.CanvasProtection;

public final class LiveOceanFixture implements ModInitializer {
    public static final OceanSectionPlan PLAN = new OceanSectionPlan(-64, 320, 40, 70);
    private static final int X = -32;
    private static final int Z = -32;
    // Experimental buffer. The independent exterior oracle remains mandatory.
    private static final int HYBRID_BUFFER = 4;
    private static final String CREATE_COMMAND = "oceancanvas-v2-fixture create confirm";
    private static final SimpleCommandExceptionType INVALID_CREATION = new SimpleCommandExceptionType(
            Component.literal("Creation requires the configured disposable overworld and exact canvas bounds"));
    private static final Set<ChunkPos> INSTALLED = ConcurrentHashMap.newKeySet();
    private static volatile Settings settings;
    private static volatile boolean creationStarted;
    private static volatile boolean operationPrepared;
    private static volatile boolean hybridInteriorEnabled;

    private record Settings(String phase, int size, Path world, CanvasGeometry geometry) {}

    @Override
    public void onInitialize() {
        try {
            String phase = System.getProperty("oceancanvas.fixture", "");
            int size = Integer.getInteger("oceancanvas.fixture.size", 0);
            boolean unaligned = Boolean.getBoolean("oceancanvas.fixture.unaligned");
            Path cwd = Path.of("").toRealPath();
            Path world = cwd.resolve("fixture-world");
            var properties = new Properties();
            try (var input = Files.newInputStream(cwd.resolve("server.properties"))) {
                properties.load(input);
            }
            boolean protectionProbe = isProtectionProbe(phase);
            require(protectionProbe || Set.of("generate", "boundary", "hybrid", "hybrid-reference", "vanilla", "reopen").contains(phase),
                    "unknown fixture phase");
            require(Set.of(1, 4, 9, 16).contains(size), "unsupported fixture side");
            require(!phase.equals("hybrid") || size > 2 * HYBRID_BUFFER, "hybrid probe requires an interior");
            require(!phase.equals("boundary") || size <= 4, "boundary probe is limited to 16 chunks");
            require(!unaligned || (size <= 4 && (protectionProbe || Set.of("boundary", "vanilla", "reopen").contains(phase))),
                    "unaligned geometry is limited to the boundary probe");
            require(!protectionProbe || (unaligned && size == 1), "protection probe requires one unaligned chunk");
            require(Files.readString(cwd.resolve(".oceancanvas-disposable")).strip().equals("OceanCanvas V2"),
                    "disposable directory marker required");
            require("fixture-world".equals(properties.getProperty("level-name"))
                    && "false".equals(properties.getProperty("generate-structures")), "unsafe server properties");
            require(!Files.isSymbolicLink(world), "fixture world cannot be a symlink");
            require(phase.equals("reopen") || protectionProbe ? Files.isRegularFile(world.resolve("level.dat"))
                    : Files.notExists(world.resolve("level.dat")), "unexpected existing world state");
            var geometry = unaligned
                    ? new CanvasGeometry(X * 16 + 1, Z * 16 + 3, (X + size) * 16 - 2, (Z + size) * 16 - 4)
                    : new CanvasGeometry(X * 16, Z * 16, (X + size) * 16, (Z + size) * 16);
            settings = new Settings(phase, size, world, geometry);
            CommandRegistrationCallback.EVENT.register((dispatcher, context, selection) -> {
                var bounds = Commands.argument("minX", IntegerArgumentType.integer())
                        .then(Commands.argument("minZ", IntegerArgumentType.integer())
                        .then(Commands.argument("maxX", IntegerArgumentType.integer())
                        .then(Commands.argument("maxZ", IntegerArgumentType.integer())
                                .executes(LiveOceanFixture::create))));
                dispatcher.register(Commands.literal("oceancanvas-v2-fixture")
                        .requires(Commands.hasPermission(Commands.LEVEL_ADMINS))
                        .then(Commands.literal("create").then(Commands.literal("confirm").then(bounds))));
            });
            ServerLifecycleEvents.SERVER_STARTED.register(LiveOceanFixture::onServerStarted);
        } catch (Exception e) {
            throw new IllegalStateException("Invalid OceanCanvas disposable fixture", e);
        }
    }

    public static CanvasGeometry geometry() {
        return settings.geometry();
    }

    private static boolean creationPhase() {
        return switch (settings.phase()) {
            case "generate", "boundary", "hybrid" -> true;
            default -> false;
        };
    }

    private static boolean isProtectionProbe(String phase) {
        return phase.equals("protect-edit") || phase.equals("protect-reopen");
    }

    private static int create(CommandContext<CommandSourceStack> command) throws CommandSyntaxException {
        var source = command.getSource();
        var bounds = geometry();
        if (!creationPhase() || creationStarted || source.getLevel().dimension() != Level.OVERWORLD
                || IntegerArgumentType.getInteger(command, "minX") != bounds.minX()
                || IntegerArgumentType.getInteger(command, "minZ") != bounds.minZ()
                || IntegerArgumentType.getInteger(command, "maxX") != bounds.maxXExclusive()
                || IntegerArgumentType.getInteger(command, "maxZ") != bounds.maxZExclusive()) {
            throw INVALID_CREATION.create();
        }
        creationStarted = true;
        run(source.getServer());
        return 1;
    }

    private static void onServerStarted(MinecraftServer server) {
        if (!creationPhase()) {
            run(server);
            return;
        }
        var dispatcher = server.getCommands().getDispatcher();
        var source = server.createCommandSourceStack();
        var bounds = geometry();
        String command = CREATE_COMMAND + " " + bounds.minX() + " " + bounds.minZ() + " "
                + bounds.maxXExclusive() + " " + bounds.maxZExclusive();
        try {
            requireRejected(source.withPermission(PermissionSet.NO_PERMISSIONS), command);
            requireRejected(source.withLevel(server.getLevel(Level.NETHER)), command);
            requireRejected(source, command + "0");
            require(!creationStarted && INSTALLED.isEmpty(), "rejected command started a canvas");
            require(dispatcher.execute(command, source) == 1 && creationStarted, "creation command did not run");
            requireRejected(source, command);
        } catch (Exception | AssertionError e) {
            server.halt(false);
            throw new IllegalStateException("OceanCanvas fixture command failed", e);
        }
    }

    private static void requireRejected(CommandSourceStack source, String command) {
        try {
            source.getServer().getCommands().getDispatcher().execute(command, source);
        } catch (CommandSyntaxException expected) {
            return;
        }
        throw new AssertionError("unsafe fixture command was accepted");
    }

    public static boolean usesNativeTerrain(ServerLevel level, ChunkPos pos) {
        var config = settings;
        return config != null && operationPrepared && level.dimension() == Level.OVERWORLD && usesNativeTerrain(config, pos)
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
            var checkpointDirectory = config.world().resolve("oceancanvas-v2");
            var spec = new CanvasCreationCheckpoint.Spec(world.dimension().identifier().toString(), world.getSeed(),
                    SharedConstants.getCurrentVersion().name(), config.geometry(), PLAN, false);
            if (isProtectionProbe(config.phase())) {
                verifyProtectedEdit(server, world, config, CanvasProtection.load(checkpointDirectory, spec));
                return;
            }
            CanvasCreationCheckpoint checkpoint = null;
            if (creationPhase()) {
                checkpoint = CanvasCreationCheckpoint.begin(checkpointDirectory, spec);
                operationPrepared = true;
            } else if (config.phase().equals("reopen")) {
                CanvasCreationCheckpoint.requireSaved(checkpointDirectory, spec);
            }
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
                        if (coverage(chunk) != CanvasGeometry.Coverage.OUTSIDE && !usesNativeTerrain(config, chunk.getPos())) {
                            for (var pos : chunk.getBlockEntitiesPos()) {
                                if (!geometry().contains(pos.getX(), pos.getZ())) continue;
                                require(config.phase().equals("hybrid"),
                                        "boundary probe cannot paint block entities at " + pos);
                                require(ChunkPos.containing(pos).equals(chunk.getPos())
                                        && pos.getY() >= PLAN.minY() && pos.getY() < PLAN.maxYExclusive()
                                        && chunk.getBlockState(pos).hasBlockEntity(), "unexpected block entity at " + pos);
                                discardedBlockEntities++;
                            }
                            boundary.add(chunk);
                        }
                    }
                }
                var light = world.getChunkSource().getLightEngine();
                for (var chunk : boundary) {
                    // The hybrid preflight permits disposal of generated block entities inside the mask.
                    for (var pos : chunk.getBlockEntitiesPos()) {
                        if (geometry().contains(pos.getX(), pos.getZ())) {
                            chunk.getBlockEntity(pos); // Consume pending NBT before removal.
                            chunk.removeBlockEntity(pos);
                        }
                    }
                    MaskedOceanTerrain.paint(world, chunk, geometry(), PLAN);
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
                    verifyChunk(world, chunk, !reference, canvas, exterior, biomes);
                }
            }
            int nativeSide = switch (config.phase()) {
                case "generate" -> config.size();
                case "hybrid" -> config.size() - 2 * HYBRID_BUFFER;
                default -> 0;
            };
            require(INSTALLED.size() == nativeSide * nativeSide,
                    "incorrect native installation count: " + INSTALLED.size());
            boolean traversal = config.phase().equals("hybrid")
                    || (config.phase().equals("reopen") && config.size() > 2 * HYBRID_BUFFER);
            if (traversal) verifyPlayerTraversal(world);
            long beforeSave = System.nanoTime();
            require(server.saveEverything(false, true, true), "flush did not save world");
            long saveMillis = (System.nanoTime() - beforeSave) / 1_000_000;
            if (checkpoint != null) checkpoint.acknowledgeSave();
            Files.writeString(Path.of(config.phase() + ".result"),
                    "canvas=" + hex.formatHex(canvas.digest()) + "\nexterior=" + hex.formatHex(exterior.digest())
                    + "\nbiomes=" + hex.formatHex(biomes.digest()) + "\nchunkRequestMillis=" + generationMillis
                    + "\nflushMillis=" + saveMillis + "\ninstalled=" + INSTALLED.size() + "\n"
                    + "discardedBlockEntities=" + discardedBlockEntities + "\n"
                    + "playerTraversal=" + traversal + "\n"
                    + (exteriorAtBarrier == null ? "" : "exteriorAtBarrier=" + exteriorAtBarrier + "\n")
                    + (beforePaint == null ? "" : "exteriorBeforePaint=" + beforePaint + "\n"));
        } catch (Exception | AssertionError e) {
            throw new IllegalStateException("OceanCanvas live fixture failed", e);
        } finally {
            server.halt(false);
        }
    }

    private static void verifyProtectedEdit(MinecraftServer server, ServerLevel world, Settings config,
            CanvasProtection protection) throws Exception {
        var bounds = config.geometry();
        var edit = new BlockPos(bounds.minX(), PLAN.floorY() + 2, bounds.minZ());
        var chunk = world.getChunk(X, Z);
        if (config.phase().equals("protect-edit")) {
            require(chunk.getBlockState(edit).is(Blocks.WATER), "expected water before the fixture edit");
            require(world.setBlock(edit, Blocks.OBSIDIAN.defaultBlockState(), Block.UPDATE_ALL), "could not place fixture edit");
        }
        require(chunk.getBlockState(edit).is(Blocks.OBSIDIAN), "protected edit was not present");
        var neighbor = edit.west();
        var outsideState = chunk.getBlockState(neighbor);
        var straddling = new CanvasGeometry(neighbor.getX(), edit.getZ(), edit.getX() + 1, edit.getZ() + 1);
        require(!MaskedOceanTerrain.paintUnprotected(world, chunk, straddling, PLAN, protection),
                "automatic painting accepted a selection overlapping protection");
        require(chunk.getBlockState(edit).is(Blocks.OBSIDIAN), "automatic terrain writes changed the protected edit");
        require(chunk.getBlockState(neighbor) == outsideState, "refused terrain write changed the exterior column");
        require(server.saveEverything(false, true, true), "protected edit flush did not save world");
        Files.writeString(Path.of(config.phase() + ".result"), "protectedEdit=preserved\n");
    }

    private static void verifyPlayerTraversal(ServerLevel world) {
        int seamX = (X + HYBRID_BUFFER) * 16;
        double z = (Z + HYBRID_BUFFER) * 16 + 8.5;
        var player = new TraversalPlayer(world);
        player.setPos(seamX - 0.75, 68, z);
        player.requireSubmerged();
        var origin = player.chunkPosition();
        player.move(MoverType.SELF, new Vec3(1.5, 0, 0));
        require(player.chunkPosition().x() == origin.x() + 1 && player.position().x() == seamX + 0.75
                && !player.isInWall(), "player movement did not cross the ocean chunk seam");
        player.requireSubmerged();

        player.setPos(seamX + 0.75, 42, z);
        player.move(MoverType.SELF, new Vec3(0, -2, 0));
        require(player.position().y() == 41 && player.onGround() && !player.isInWall(),
                "ocean floor did not stop downward player movement");
        player.requireSubmerged();
    }

    private static final class TraversalPlayer extends ServerPlayer {
        TraversalPlayer(ServerLevel world) {
            super(world.getServer(), world, new GameProfile(UUID.randomUUID(), "ocean-fixture"),
                    ClientInformation.createDefault());
            GameType.SURVIVAL.updatePlayerAbilities(getAbilities());
        }

        @Override
        public GameType gameMode() {
            return GameType.SURVIVAL;
        }

        @Override
        public boolean isClientAuthoritative() {
            return false;
        }

        void requireSubmerged() {
            updateFluidInteraction();
            require(isInWater() && isEyeInFluid(FluidTags.WATER), "player is not submerged in the ocean");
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
        for (var row : chunks) {
            for (var chunk : row) {
                if (chunk != null && coverage(chunk) != CanvasGeometry.Coverage.FULL) {
                    verifyChunk(world, chunk, false, null, terrain, null);
                }
            }
        }
        return terrain.digest();
    }

    private static CanvasGeometry.Coverage coverage(LevelChunk chunk) {
        return geometry().coverage(chunk.getPos().x(), chunk.getPos().z());
    }

    private static void verifyChunk(ServerLevel world, LevelChunk chunk, boolean ocean,
            MessageDigest canvas, MessageDigest exterior, MessageDigest biomes) throws Exception {
        require(chunk.getPersistedStatus() == ChunkStatus.FULL && chunk.isLightCorrect(),
                "chunk not fully generated and lit " + chunk.getPos());
        require(chunk.getAllStarts().isEmpty() && chunk.getAllReferences().isEmpty(),
                "structure generation must be disabled");
        if (ocean) {
            for (var entityPos : chunk.getBlockEntitiesPos()) {
                require(!geometry().contains(entityPos.getX(), entityPos.getZ()), "block entity remains in ocean " + entityPos);
            }
        }
        var baseX = chunk.getPos().getMinBlockX();
        var baseZ = chunk.getPos().getMinBlockZ();
        var pos = new BlockPos.MutableBlockPos();
        var canvasData = digestStream(canvas);
        var exteriorData = digestStream(exterior);
        var biomeData = digestStream(biomes);
        var mask = new boolean[16][16];
        var bounds = geometry();
        for (int z = 0; z < 16; z++) {
            for (int x = 0; x < 16; x++) {
                mask[z][x] = baseX + x >= bounds.minX() && baseX + x < bounds.maxXExclusive()
                        && baseZ + z >= bounds.minZ() && baseZ + z < bounds.maxZExclusive();
            }
        }
        for (int y = chunk.getMinY(); y <= chunk.getMaxY(); y++) {
            var expected = y == -64 ? Blocks.BEDROCK : y < 40 ? Blocks.STONE :
                    y == 40 ? Blocks.SAND : y <= 70 ? Blocks.WATER : Blocks.AIR;
            for (int z = 0; z < 16; z++) {
                for (int x = 0; x < 16; x++) {
                    pos.set(baseX + x, y, baseZ + z);
                    var state = chunk.getBlockState(pos);
                    if (ocean && mask[z][x] && (state != expected.defaultBlockState()
                            || chunk.getFluidState(pos) != expected.defaultBlockState().getFluidState())) {
                        throw new AssertionError("terrain mismatch at " + pos + ": " + state);
                    }
                    (mask[z][x] ? canvasData : exteriorData).writeInt(Block.getId(state));
                    if (biomes != null && (x | y | z) % 4 == 0) {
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
                    if (ocean && mask[z][x]) require(height == (type == Heightmap.Types.OCEAN_FLOOR ? 40 : 70),
                            "incorrect live heightmap " + type + " at " + chunk.getPos());
                    (mask[z][x] ? canvasData : exteriorData).writeInt(height);
                }
            }
        }
        if (ocean && mask[8][8]) {
            var light = world.getChunkSource().getLightEngine();
            require(light.getLayerListener(LightLayer.SKY).getLightValue(pos.set(baseX + 8, 74, baseZ + 8)) == 15,
                    "no open sky light above ocean");
            require(light.getLayerListener(LightLayer.SKY).getLightValue(pos.set(baseX + 8, 50, baseZ + 8)) < 15,
                    "ocean water did not attenuate sky light");
            require(light.getLayerListener(LightLayer.BLOCK).getLightValue(pos.set(baseX + 8, 50, baseZ + 8)) == 0,
                    "unexpected block light inside ocean");
        }
    }

    private static DataOutputStream digestStream(MessageDigest digest) {
        var sink = OutputStream.nullOutputStream();
        return new DataOutputStream(digest == null ? sink : new DigestOutputStream(sink, digest));
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
