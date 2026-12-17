package net.oceancanvas.v2.operation;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import net.oceancanvas.v2.CanvasGeometry;

/** In-memory admission registry. Share one instance per owning world.
 * Hold leases through all writes, lighting and save completion.
 * This is not a persistent recovery mechanism. */
public final class CanvasOperationLeases {
    private final List<Lease> active = new ArrayList<>();

    public synchronized Optional<Lease> tryAcquire(String dimension, CanvasGeometry bounds) {
        Objects.requireNonNull(dimension);
        Objects.requireNonNull(bounds);
        for (Lease lease : active) {
            if (lease.bounds == null || (lease.dimension.equals(dimension) && sharesChunk(lease.bounds, bounds)))
                return Optional.empty();
        }
        Lease lease = new Lease(dimension, bounds);
        active.add(lease);
        return Optional.of(lease);
    }

    /** Reserve the entire owning world, including all dimensions, for inventory changes.
     * Hold through discovery, mutation, and durable save acknowledgement. */
    public synchronized Optional<Lease> tryAcquireExclusive() {
        if (!active.isEmpty()) return Optional.empty();
        Lease lease = new Lease(null, null);
        active.add(lease);
        return Optional.of(lease);
    }

    private static boolean sharesChunk(CanvasGeometry a, CanvasGeometry b) {
        return Math.floorDiv(a.minX(), 16) <= Math.floorDiv(b.maxXExclusive() - 1, 16)
            && Math.floorDiv(b.minX(), 16) <= Math.floorDiv(a.maxXExclusive() - 1, 16)
            && Math.floorDiv(a.minZ(), 16) <= Math.floorDiv(b.maxZExclusive() - 1, 16)
            && Math.floorDiv(b.minZ(), 16) <= Math.floorDiv(a.maxZExclusive() - 1, 16);
    }

    public final class Lease implements AutoCloseable {
        private final String dimension;
        private final CanvasGeometry bounds;

        private Lease(String dimension, CanvasGeometry bounds) {
            this.dimension = dimension;
            this.bounds = bounds;
        }

        @Override public void close() {
            synchronized (CanvasOperationLeases.this) {
                active.remove(this);
            }
        }
    }
}
