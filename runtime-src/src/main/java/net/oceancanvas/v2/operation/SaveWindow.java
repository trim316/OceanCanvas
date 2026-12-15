package net.oceancanvas.v2.operation;

import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;

/**
 * Server-thread admission limiter. A completed chunk ticket does not imply that
 * the corresponding terrain has been saved. Request an I/O barrier at the end
 * of each batch. Allow at most one more batch while that barrier is pending.
 * The caller must still perform a final synchronous world save.
 */
public final class SaveWindow {
    private final int batch;
    private int next;
    private CompletableFuture<Void> barrier = CompletableFuture.completedFuture(null);
    public SaveWindow(int batch) {
        if (batch < 1) throw new IllegalArgumentException("Invalid write window");
        this.batch = batch;
        next = batch;
    }

    public boolean admit(int verified, boolean finalBatch, Supplier<CompletableFuture<Void>> sync) {
        if (barrier.isDone()) barrier.join(); // surface storage exceptions immediately
        if (finalBatch) return barrier.isDone();
        if (verified < next) return true;
        if (!barrier.isDone()) return false;
        barrier = sync.get();
        if (barrier.isDone()) barrier.join();
        next = Math.addExact(verified, batch);
        return true;
    }
}
