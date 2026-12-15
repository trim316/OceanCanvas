package net.oceancanvas.v2.operation;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.channels.OverlappingFileLockException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.Arrays;
import java.util.Objects;
import java.util.UUID;
import net.oceancanvas.v2.CanvasGeometry;
import net.oceancanvas.v2.OceanSectionPlan;

/** Immutable creation intent and save receipt, placed inside the owning world. */
public final class CanvasCreationCheckpoint {
    private static final int SCHEMA = 1;
    private static final int MAX_RECORD_BYTES = 4096;
    private static final String INTENT = "creation.intent";
    private static final String SAVED = "creation.saved";

    public record Spec(String dimension, long seed, String minecraftVersion, CanvasGeometry geometry,
            OceanSectionPlan profile, boolean structuresEnabled) {
        public Spec {
            if (Objects.requireNonNull(dimension).isBlank() || Objects.requireNonNull(minecraftVersion).isBlank()) {
                throw new IllegalArgumentException("Dimension and Minecraft version are required");
            }
            Objects.requireNonNull(geometry);
            Objects.requireNonNull(profile);
        }
    }

    private final Path directory;
    private final byte[] intent;

    private CanvasCreationCheckpoint(Path directory, byte[] intent) {
        this.directory = directory;
        this.intent = intent;
    }

    public static CanvasCreationCheckpoint begin(Path directory, Spec spec) throws IOException {
        var intent = encode(UUID.randomUUID(), spec);
        Files.createDirectories(directory);
        withLock(directory, () -> {
            if (Files.exists(directory.resolve(INTENT)) || Files.exists(directory.resolve(SAVED))
                    || Files.exists(directory.resolve(SAVED + ".tmp"))) {
                throw new IOException("Creation checkpoint already exists");
            }
            publish(directory.resolve(INTENT), intent);
        });
        return new CanvasCreationCheckpoint(directory, intent);
    }

    /** Call only after Minecraft acknowledges the final save. Retrying is idempotent. */
    public void acknowledgeSave() throws IOException {
        withLock(directory, () -> {
            requireMatching(read(directory.resolve(INTENT)), intent, "Creation intent changed");
            var receipt = directory.resolve(SAVED);
            if (Files.exists(receipt)) {
                requireMatching(read(receipt), intent, "Save receipt does not match creation intent");
            } else {
                publish(receipt, intent);
            }
        });
    }

    public static void requireSaved(Path directory, Spec expected) throws IOException {
        withLock(directory, () -> {
            var intent = read(directory.resolve(INTENT));
            try (var input = new DataInputStream(new ByteArrayInputStream(intent))) {
                if (input.readInt() != SCHEMA) throw new IOException("Unsupported creation checkpoint schema");
                var operationId = new UUID(input.readLong(), input.readLong());
                requireMatching(intent, encode(operationId, expected), "Creation identity does not match the world");
            }
            requireMatching(read(directory.resolve(SAVED)), intent, "Save receipt does not match creation intent");
        });
    }

    /** Decode a completed checkpoint without trusting a caller-supplied geometry. */
    public static Spec readSaved(Path directory, long expectedSeed, String expectedVersion) throws IOException {
        var decoded = new Spec[1];
        withLock(directory, () -> {
            var intent = read(directory.resolve(INTENT));
            if (intent.length > MAX_RECORD_BYTES) throw new IOException("Oversized creation checkpoint");
            try (var input = new DataInputStream(new ByteArrayInputStream(intent))) {
                if (input.readInt() != SCHEMA) throw new IOException("Unsupported creation checkpoint schema");
                var operationId = new UUID(input.readLong(), input.readLong());
                var spec = new Spec(input.readUTF(), input.readLong(), input.readUTF(),
                        new CanvasGeometry(input.readInt(), input.readInt(), input.readInt(), input.readInt()),
                        new OceanSectionPlan(input.readInt(), input.readInt(), input.readInt(), input.readInt()),
                        input.readBoolean());
                requireMatching(intent, encode(operationId, spec), "Noncanonical creation checkpoint");
                if (spec.seed() != expectedSeed || !spec.minecraftVersion().equals(expectedVersion)) {
                    throw new IOException("Creation identity does not match the world");
                }
                requireMatching(read(directory.resolve(SAVED)), intent, "Save receipt does not match creation intent");
                decoded[0] = spec;
            } catch (IllegalArgumentException e) {
                throw new IOException("Invalid creation checkpoint", e);
            }
        });
        return decoded[0];
    }

    private static byte[] encode(UUID operationId, Spec spec) throws IOException {
        var buffer = new ByteArrayOutputStream();
        try (var output = new DataOutputStream(buffer)) {
            output.writeInt(SCHEMA);
            output.writeLong(operationId.getMostSignificantBits());
            output.writeLong(operationId.getLeastSignificantBits());
            output.writeUTF(spec.dimension());
            output.writeLong(spec.seed());
            output.writeUTF(spec.minecraftVersion());
            var geometry = spec.geometry();
            output.writeInt(geometry.minX());
            output.writeInt(geometry.minZ());
            output.writeInt(geometry.maxXExclusive());
            output.writeInt(geometry.maxZExclusive());
            var profile = spec.profile();
            output.writeInt(profile.minY());
            output.writeInt(profile.maxYExclusive());
            output.writeInt(profile.floorY());
            output.writeInt(profile.seaY());
            output.writeBoolean(spec.structuresEnabled());
        }
        if (buffer.size() > MAX_RECORD_BYTES) throw new IOException("Creation checkpoint exceeds maximum size");
        return buffer.toByteArray();
    }

    private static void publish(Path path, byte[] bytes) throws IOException {
        var staged = path.resolveSibling(path.getFileName() + ".tmp");
        try (var channel = FileChannel.open(staged, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE)) {
            var buffer = ByteBuffer.wrap(bytes);
            while (buffer.hasRemaining()) channel.write(buffer);
            channel.force(true);
        }
        Files.move(staged, path, StandardCopyOption.ATOMIC_MOVE);
    }

    private static byte[] read(Path path) throws IOException {
        if (Files.exists(path.resolveSibling(path.getFileName() + ".tmp"))) {
            throw new IOException("Staged creation checkpoint requires reconciliation: " + path.getFileName());
        }
        try (var input = Files.newInputStream(path)) {
            return input.readNBytes(MAX_RECORD_BYTES + 1);
        }
    }

    private static void requireMatching(byte[] actual, byte[] expected, String message) throws IOException {
        if (!Arrays.equals(actual, expected)) throw new IOException(message);
    }

    @FunctionalInterface
    private interface LockedAction {
        void run() throws IOException;
    }

    private static void withLock(Path directory, LockedAction action) throws IOException {
        try (var channel = FileChannel.open(directory.resolve("creation.lock"),
                StandardOpenOption.CREATE, StandardOpenOption.WRITE);
                var lock = channel.tryLock()) {
            if (lock == null) throw new IOException("Creation checkpoint has an active writer");
            action.run();
        } catch (OverlappingFileLockException e) {
            throw new IOException("Creation checkpoint has an active writer", e);
        }
    }
}
