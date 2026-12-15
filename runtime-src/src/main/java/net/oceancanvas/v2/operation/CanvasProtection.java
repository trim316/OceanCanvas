package net.oceancanvas.v2.operation;

import java.io.IOException;
import java.nio.file.Path;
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

    public boolean protectsChunk(String dimension, int chunkX, int chunkZ) {
        Objects.requireNonNull(dimension);
        return creations.stream().anyMatch(creation -> creation.dimension().equals(dimension)
                && creation.geometry().coverage(chunkX, chunkZ) != CanvasGeometry.Coverage.OUTSIDE);
    }
}
