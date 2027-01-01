package net.oceancanvas.v2.operation;

import java.io.IOException;
import java.nio.file.Path;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import net.oceancanvas.v2.CanvasGeometry;

/** Immutable protection snapshot reconstructed from acknowledged creation checkpoints. */
public final class CanvasProtection {
    private final List<CanvasCreationCheckpoint.Spec> creations;

    private CanvasProtection(List<CanvasCreationCheckpoint.Spec> creations) {
        this.creations = List.copyOf(creations);
    }

    public static CanvasProtection load(Path directory, CanvasCreationCheckpoint.Spec expected) throws IOException {
        return loadAll(Map.of(directory, expected));
    }

    /** Caller must supply the complete checkpoint inventory for the owning world.
     * No partial snapshot is returned if any checkpoint is ambiguous. */
    public static CanvasProtection loadAll(Map<Path, CanvasCreationCheckpoint.Spec> inventory) throws IOException {
        var entries = Map.copyOf(inventory);
        var verified = new ArrayList<CanvasCreationCheckpoint.Spec>();
        for (var entry : entries.entrySet()) {
            CanvasCreationCheckpoint.requireSaved(entry.getKey(), entry.getValue());
            verified.add(entry.getValue());
        }
        return new CanvasProtection(verified);
    }

    /** Discover a dedicated checkpoint root. Caller must hold world-wide admission
     * exclusion across discovery and operation admission. Every child must be a
     * completed checkpoint directory; unknown entries fail closed. */
    public static CanvasProtection discover(Path root, long seed, String version) throws IOException {
        if (!Files.isDirectory(root, LinkOption.NOFOLLOW_LINKS)) {
            throw new IOException("Missing or invalid checkpoint root");
        }
        var verified = new ArrayList<CanvasCreationCheckpoint.Spec>();
        try (var entries = Files.newDirectoryStream(root)) {
            for (var entry : entries) {
                if (!Files.isDirectory(entry, LinkOption.NOFOLLOW_LINKS)) {
                    throw new IOException("Unexpected checkpoint inventory entry: " + entry);
                }
                verified.add(CanvasCreationCheckpoint.readSaved(entry, seed, version));
            }
        } catch (java.nio.file.DirectoryIteratorException e) {
            throw e.getCause();
        }
        return new CanvasProtection(verified);
    }

    public boolean overlaps(String dimension, CanvasGeometry requested) {
        Objects.requireNonNull(dimension);
        Objects.requireNonNull(requested);
        return creations.stream().anyMatch(creation -> {
            var bounds = creation.geometry();
            return creation.dimension().equals(dimension)
                    && requested.minX() < bounds.maxXExclusive()
                    && requested.maxXExclusive() > bounds.minX()
                    && requested.minZ() < bounds.maxZExclusive()
                    && requested.maxZExclusive() > bounds.minZ();
        });
    }

    /** Conservative admission for operations that can write entire chunks.
     * Exact block overlap remains available for boundary-preserving operations. */
    public boolean overlapsChunks(String dimension, CanvasGeometry requested) {
        Objects.requireNonNull(dimension);
        Objects.requireNonNull(requested);
        return creations.stream().anyMatch(creation -> {
            var bounds = creation.geometry();
            return creation.dimension().equals(dimension)
                    && Math.floorDiv(requested.minX(), 16) <= Math.floorDiv(bounds.maxXExclusive() - 1, 16)
                    && Math.floorDiv(bounds.minX(), 16) <= Math.floorDiv(requested.maxXExclusive() - 1, 16)
                    && Math.floorDiv(requested.minZ(), 16) <= Math.floorDiv(bounds.maxZExclusive() - 1, 16)
                    && Math.floorDiv(bounds.minZ(), 16) <= Math.floorDiv(requested.maxZExclusive() - 1, 16);
        });
    }

    /** Acquire exclusive admission before reading the inventory. The caller owns
     * the returned lease and must retain it through mutation, lighting and save.
     * A failed discovery or protected selection releases admission immediately. */
    public static CanvasOperationLeases.Lease admitCreation(CanvasOperationLeases registry,
            Path root, long seed, String version, String dimension, CanvasGeometry requested)
            throws IOException {
        Objects.requireNonNull(dimension);
        Objects.requireNonNull(requested);
        var lease = registry.tryAcquireExclusive()
                .orElseThrow(() -> new IOException("Another canvas operation is active"));
        boolean admitted = false;
        try {
            if (discover(root, seed, version).overlapsChunks(dimension, requested)) {
                throw new IOException("Requested creation overlaps protected terrain");
            }
            admitted = true;
            return lease;
        } finally {
            if (!admitted) lease.close();
        }
    }

    /** Admit a regional operation that must not mutate any saved canvas.
     * The regional lease excludes inventory-changing creation until close.
     * All inventory writers must use the same world registry.
     */
    public static CanvasOperationLeases.Lease admitUnprotectedRegion(CanvasOperationLeases registry,
            Path root, long seed, String version, String dimension, CanvasGeometry requested)
            throws IOException {
        var lease = registry.tryAcquire(dimension, requested)
                .orElseThrow(() -> new IOException("Overlapping canvas operation is active"));
        boolean admitted = false;
        try {
            if (discover(root, seed, version).overlapsChunks(dimension, requested)) {
                throw new IOException("Requested operation overlaps protected terrain");
            }
            admitted = true;
            return lease;
        } finally {
            if (!admitted) lease.close();
        }
    }

    /** Run a synchronous creation under exclusive ownership. The action must
     * return only after terrain, lighting and the final Minecraft save complete.
     * Any failure leaves the intent in place for fail-closed recovery. */
    public static void create(CanvasOperationLeases registry, Path root,
            CanvasCreationCheckpoint.Spec spec, SavedCreation action) throws IOException {
        Objects.requireNonNull(action);
        try (var creation = beginCreation(registry, root, spec)) {
            action.run();
            creation.acknowledgeSave();
        }
    }

    /** Begin a creation whose lifetime may span multiple server ticks.
     * Closing without acknowledgement retains the persistent recovery intent. */
    public static PendingCreation beginCreation(CanvasOperationLeases registry, Path root,
            CanvasCreationCheckpoint.Spec spec) throws IOException {
        var lease = admitCreation(registry, root, spec.seed(), spec.minecraftVersion(),
                spec.dimension(), spec.geometry());
        boolean transferred = false;
        try {
            var directory = root.resolve(java.util.UUID.randomUUID().toString());
            Files.createDirectory(directory);
            var pending = new PendingCreation(lease, CanvasCreationCheckpoint.begin(directory, spec));
            transferred = true;
            return pending;
        } finally {
            if (!transferred) lease.close();
        }
    }

    public static final class PendingCreation implements AutoCloseable {
        private final CanvasOperationLeases.Lease lease;
        private final CanvasCreationCheckpoint checkpoint;
        private boolean closed;

        private PendingCreation(CanvasOperationLeases.Lease lease, CanvasCreationCheckpoint checkpoint) {
            this.lease = lease;
            this.checkpoint = checkpoint;
        }

        /** Call only after terrain, lighting and durable world save complete. */
        public synchronized void acknowledgeSave() throws IOException {
            if (closed) throw new IOException("Creation ownership already released");
            checkpoint.acknowledgeSave();
        }

        @Override public synchronized void close() {
            if (!closed) {
                closed = true;
                lease.close();
            }
        }
    }

    @FunctionalInterface
    public interface SavedCreation {
        void run() throws IOException;
    }

    public boolean protectsChunk(String dimension, int chunkX, int chunkZ) {
        Objects.requireNonNull(dimension);
        return creations.stream().anyMatch(creation -> creation.dimension().equals(dimension)
                && creation.geometry().coverage(chunkX, chunkZ) != CanvasGeometry.Coverage.OUTSIDE);
    }
}
