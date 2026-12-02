package net.oceancanvas.v2.operation;

import java.io.IOException;
import java.nio.file.Path;
import net.oceancanvas.v2.CanvasGeometry;

/** Exact block protection reconstructed from a completed creation checkpoint. */
public final class CanvasProtection {
    private final CanvasCreationCheckpoint.Spec creation;

    private CanvasProtection(CanvasCreationCheckpoint.Spec creation) {
        this.creation = creation;
    }

    public static CanvasProtection load(Path directory, CanvasCreationCheckpoint.Spec expected) throws IOException {
        CanvasCreationCheckpoint.requireSaved(directory, expected);
        return new CanvasProtection(expected);
    }

    public boolean overlaps(String dimension, CanvasGeometry requested) {
        var protectedBounds = creation.geometry();
        return creation.dimension().equals(dimension)
                && requested.minX() < protectedBounds.maxXExclusive()
                && requested.maxXExclusive() > protectedBounds.minX()
                && requested.minZ() < protectedBounds.maxZExclusive()
                && requested.maxZExclusive() > protectedBounds.minZ();
    }

    public boolean protectsChunk(String dimension, int chunkX, int chunkZ) {
        return creation.dimension().equals(dimension)
                && creation.geometry().coverage(chunkX, chunkZ) != CanvasGeometry.Coverage.OUTSIDE;
    }
}
