package net.oceancanvas.v2;

import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import net.oceancanvas.v2.operation.CanvasCreationCheckpoint;
import net.oceancanvas.v2.operation.CanvasProtection;

public final class CanvasCreationCheckpointTest {
    public static void main(String[] args) throws IOException {
        testOperationLeases();
        testExclusiveOperationLeases();
        testConcurrentAdmission();
        testConcurrentRegionalAdmission();
        testDiscovery();
        testManagedCreation();
        testPendingCreation();
        var root = Files.createTempDirectory("oceancanvas-v2-checkpoint-");
        var stagedDirectory = root.resolve("interrupted");
        var completedDirectory = root.resolve("completed");
        var secondDirectory = root.resolve("second");
        var intentStage = stagedDirectory.resolve("creation.intent.tmp");
        var geometry = new CanvasGeometry(-511, -509, -498, -500);
        var profile = new OceanSectionPlan(-64, 320, 40, 70);
        var spec = new CanvasCreationCheckpoint.Spec("minecraft:overworld", 261203, "26.2", geometry, profile, false);
        try {
            Files.createDirectory(stagedDirectory);
            Files.writeString(intentStage, "incomplete intent");
            refuses(() -> CanvasCreationCheckpoint.begin(stagedDirectory, spec));
            if (!Files.readString(intentStage).equals("incomplete intent")) {
                throw new AssertionError("creation replaced staged recovery evidence");
            }

            var checkpoint = CanvasCreationCheckpoint.begin(completedDirectory, spec);
            refuses(() -> CanvasCreationCheckpoint.begin(completedDirectory, spec));
            refuses(() -> CanvasCreationCheckpoint.requireSaved(completedDirectory, spec));
            refuses(() -> CanvasProtection.load(completedDirectory, spec));
            refuses(() -> CanvasCreationCheckpoint.readSaved(completedDirectory, spec.seed(), spec.minecraftVersion()));
            try (var channel = FileChannel.open(completedDirectory.resolve("creation.lock"), StandardOpenOption.WRITE);
                    var lock = channel.lock()) {
                refuses(checkpoint::acknowledgeSave);
            }
            checkpoint.acknowledgeSave();
            checkpoint.acknowledgeSave();
            CanvasCreationCheckpoint.requireSaved(completedDirectory, spec);
            if (!spec.equals(CanvasCreationCheckpoint.readSaved(completedDirectory, spec.seed(), spec.minecraftVersion()))) {
                throw new AssertionError("decoded checkpoint identity differs from original");
            }
            refuses(() -> CanvasCreationCheckpoint.readSaved(completedDirectory, spec.seed() + 1, spec.minecraftVersion()));
            refuses(() -> CanvasCreationCheckpoint.readSaved(completedDirectory, spec.seed(), "wrong-version"));
            try (var channel = FileChannel.open(completedDirectory.resolve("creation.lock"), StandardOpenOption.WRITE);
                    var lock = channel.lock()) {
                refuses(() -> CanvasCreationCheckpoint.readSaved(completedDirectory, spec.seed(), spec.minecraftVersion()));
            }
            var protection = CanvasProtection.load(completedDirectory, spec);
            var touching = new CanvasGeometry(-512, -509, -511, -508);
            var crossing = new CanvasGeometry(-512, -509, -510, -508);
            if (protection.overlaps("minecraft:overworld", touching)
                    || !protection.overlaps("minecraft:overworld", crossing)
                    || protection.overlaps("minecraft:the_nether", geometry)
                    || !protection.protectsChunk("minecraft:overworld", -32, -32)
                    || protection.protectsChunk("minecraft:overworld", -31, -32)) {
                throw new AssertionError("protection did not preserve exact bounds or dimension");
            }
            var secondBounds = new CanvasGeometry(32, 48, 49, 65);
            var secondSpec = new CanvasCreationCheckpoint.Spec("minecraft:overworld", 261203, "26.2",
                    secondBounds, profile, false);
            var second = CanvasCreationCheckpoint.begin(secondDirectory, secondSpec);
            var inventory = java.util.Map.of(completedDirectory, spec, secondDirectory, secondSpec);
            refuses(() -> CanvasProtection.loadAll(inventory));
            second.acknowledgeSave();
            var multiple = CanvasProtection.loadAll(inventory);
            if (!multiple.overlaps("minecraft:overworld", geometry)
                    || !multiple.overlaps("minecraft:overworld", secondBounds)
                    || !multiple.protectsChunk("minecraft:overworld", 3, 4)
                    || multiple.overlaps("minecraft:the_nether", secondBounds)
                    || multiple.overlaps("minecraft:overworld", new CanvasGeometry(0, 0, 1, 1))) {
                throw new AssertionError("multi-canvas snapshot lost protection or widened bounds");
            }
            var differentSeed = new CanvasCreationCheckpoint.Spec("minecraft:overworld", 261202, "26.2", geometry, profile, false);
            refuses(() -> CanvasCreationCheckpoint.requireSaved(completedDirectory, differentSeed));

            var receipt = completedDirectory.resolve("creation.saved");
            var receiptStage = completedDirectory.resolve("creation.saved.tmp");
            Files.writeString(receiptStage, "ambiguous save");
            refuses(() -> CanvasCreationCheckpoint.requireSaved(completedDirectory, spec));
            refuses(checkpoint::acknowledgeSave);
            refuses(() -> CanvasCreationCheckpoint.readSaved(completedDirectory, spec.seed(), spec.minecraftVersion()));
            Files.delete(receiptStage);
            Files.write(receipt, new byte[] { 0 }, StandardOpenOption.APPEND);
            refuses(() -> CanvasCreationCheckpoint.requireSaved(completedDirectory, spec));
            refuses(checkpoint::acknowledgeSave);
            refuses(() -> CanvasProtection.loadAll(inventory));
            refuses(() -> CanvasCreationCheckpoint.readSaved(completedDirectory, spec.seed(), spec.minecraftVersion()));
            var intent = secondDirectory.resolve("creation.intent");
            Files.write(intent, new byte[] { 0 }, StandardOpenOption.APPEND);
            refuses(() -> CanvasCreationCheckpoint.readSaved(secondDirectory, spec.seed(), spec.minecraftVersion()));
        } finally {
            cleanCheckpoint(secondDirectory);
            cleanCheckpoint(stagedDirectory);
            cleanCheckpoint(completedDirectory);
            Files.delete(root);
        }
        System.out.println("CanvasCreationCheckpointTest PASS");
    }

    private static void testPendingCreation() throws IOException {
        var root = Files.createTempDirectory("oceancanvas-v2-pending-");
        var registry = new net.oceancanvas.v2.operation.CanvasOperationLeases();
        var dimension = "minecraft:overworld";
        var bounds = new CanvasGeometry(0, 0, 16, 16);
        var distant = new CanvasGeometry(32, 32, 48, 48);
        var profile = new OceanSectionPlan(-64, 320, 40, 70);
        var spec = new CanvasCreationCheckpoint.Spec(dimension, 261203, "26.2", bounds, profile, false);
        var second = new CanvasCreationCheckpoint.Spec(dimension, 261203, "26.2", distant, profile, false);
        try {
            var pending = CanvasProtection.beginCreation(registry, root, spec);
            try (pending) {
                refuses(() -> CanvasProtection.discover(root, 261203, "26.2"));
                refuses(() -> CanvasProtection.beginCreation(registry, root, second));
                if (registry.tryAcquire(dimension, distant).isPresent())
                    throw new AssertionError("pending creation lost ownership before save");
                pending.acknowledgeSave();
                pending.acknowledgeSave();
                if (!CanvasProtection.discover(root, 261203, "26.2").overlaps(dimension, bounds))
                    throw new AssertionError("acknowledged creation missing protection");
                refuses(() -> CanvasProtection.beginCreation(registry, root, second));
            }
            refuses(pending::acknowledgeSave);
            refuses(() -> CanvasProtection.beginCreation(registry, root, spec));
            try (var interrupted = CanvasProtection.beginCreation(registry, root, second)) {
                pending.close();
                if (registry.tryAcquireExclusive().isPresent())
                    throw new AssertionError("stale close released active creation");
            }
            try (var released = registry.tryAcquireExclusive().orElseThrow()) {
                // Interrupted operation releases ownership, not recovery evidence.
            }
            refuses(() -> CanvasProtection.discover(root, 261203, "26.2"));
            var restarted = new net.oceancanvas.v2.operation.CanvasOperationLeases();
            refuses(() -> CanvasProtection.beginCreation(restarted, root, second));
            // A fresh registry must not bypass unresolved persistent intent.
            var free = new CanvasGeometry(128, 128, 144, 144);
            refuses(() -> CanvasProtection.admitUnprotectedRegion(restarted, root, 261203, "26.2", dimension, free));
            refuses(() -> CanvasProtection.admitUnprotectedRegion(restarted, root, 261203, "26.2", "minecraft:the_nether", free));
            try (var released = restarted.tryAcquireExclusive().orElseThrow()) {
                // Failed regional admission must release its lease.
            }
            try (var entries = Files.list(root)) {
                var unresolved = entries.toList().stream()
                        .filter(directory -> !Files.exists(directory.resolve("creation.saved")))
                        .toList();
                if (unresolved.size() != 1
                        || !Files.isRegularFile(unresolved.get(0).resolve("creation.intent"))) {
                    throw new AssertionError("regional refusal removed persistent recovery evidence");
                }
            }
        } finally {
            try (var entries = Files.list(root)) {
                for (var directory : entries.toList()) cleanCheckpoint(directory);
            }
            Files.delete(root);
        }
    }

    private static void testManagedCreation() throws IOException {
        var root = Files.createTempDirectory("oceancanvas-v2-managed-");
        var registry = new net.oceancanvas.v2.operation.CanvasOperationLeases();
        var dimension = "minecraft:overworld";
        var bounds = new CanvasGeometry(0, 0, 16, 16);
        var distant = new CanvasGeometry(32, 32, 48, 48);
        var profile = new OceanSectionPlan(-64, 320, 40, 70);
        var spec = new CanvasCreationCheckpoint.Spec(dimension, 261203, "26.2", bounds, profile, false);
        var second = new CanvasCreationCheckpoint.Spec(dimension, 261203, "26.2", distant, profile, false);
        try {
            CanvasProtection.create(registry, root, spec, () -> {
                if (registry.tryAcquireExclusive().isPresent()
                        || registry.tryAcquire(dimension, distant).isPresent()) {
                    throw new AssertionError("managed creation lost exclusive ownership");
                }
                try (var entries = Files.list(root)) {
                    var directories = entries.toList();
                    if (directories.size() != 1
                            || !Files.isRegularFile(directories.get(0).resolve("creation.intent"))
                            || Files.exists(directories.get(0).resolve("creation.saved"))) {
                        throw new AssertionError("intent must precede mutation and receipt must follow save");
                    }
                }
                refuses(() -> CanvasProtection.create(registry, root, second,
                        () -> { throw new AssertionError("nested creation ran"); }));
            });
            if (!CanvasProtection.discover(root, 261203, "26.2").overlaps(dimension, bounds)) {
                throw new AssertionError("successful creation was not protected");
            }
            refuses(() -> CanvasProtection.create(registry, root, spec,
                    () -> { throw new AssertionError("protected creation ran"); }));
            var failure = new IOException("injected save failure");
            try {
                CanvasProtection.create(registry, root, second, () -> { throw failure; });
                throw new AssertionError("failed save was accepted");
            } catch (IOException actual) {
                if (actual != failure) throw actual;
            }
            try (var released = registry.tryAcquireExclusive().orElseThrow()) {
                // Failed callback must release ownership but retain persistent intent.
            }
            refuses(() -> CanvasProtection.discover(root, 261203, "26.2"));
            var restarted = new net.oceancanvas.v2.operation.CanvasOperationLeases();
            refuses(() -> CanvasProtection.create(restarted, root, second,
                    () -> { throw new AssertionError("interrupted creation was admitted after restart"); }));
        } finally {
            try (var entries = Files.list(root)) {
                for (var directory : entries.toList()) cleanCheckpoint(directory);
            }
            Files.delete(root);
        }
    }

    private static void testDiscovery() throws IOException {
        var root = Files.createTempDirectory("oceancanvas-v2-inventory-");
        var first = root.resolve("first");
        var second = root.resolve("second");
        var unexpected = root.resolve("unexpected");
        var profile = new OceanSectionPlan(-64, 320, 40, 70);
        var a = new CanvasGeometry(-511, -509, -498, -500);
        var b = new CanvasGeometry(32, 48, 49, 65);
        var dimension = "minecraft:overworld";
        try {
            refuses(() -> CanvasProtection.discover(first, 261203, "26.2"));
            if (CanvasProtection.discover(root, 261203, "26.2").overlaps(dimension, a)) {
                throw new AssertionError("empty inventory protects terrain");
            }
            CanvasCreationCheckpoint.begin(first, new CanvasCreationCheckpoint.Spec(
                    dimension, 261203, "26.2", a, profile, false)).acknowledgeSave();
            var pending = CanvasCreationCheckpoint.begin(second, new CanvasCreationCheckpoint.Spec(
                    dimension, 261203, "26.2", b, profile, false));
            refuses(() -> CanvasProtection.discover(root, 261203, "26.2"));
            pending.acknowledgeSave();
            var discovered = CanvasProtection.discover(root, 261203, "26.2");
            if (!discovered.overlaps(dimension, a) || !discovered.overlaps(dimension, b)
                    || !discovered.protectsChunk(dimension, 3, 4)
                    || discovered.overlaps("minecraft:the_nether", b)
                    || discovered.overlaps(dimension, new CanvasGeometry(0, 0, 1, 1))) {
                throw new AssertionError("discovered inventory lost exact protection");
            }
            var registry = new net.oceancanvas.v2.operation.CanvasOperationLeases();
            var free = new CanvasGeometry(0, 0, 16, 16);
            refuses(() -> CanvasProtection.admitCreation(registry, root, 261203, "26.2", dimension, a));
            refuses(() -> CanvasProtection.admitUnprotectedRegion(registry, root, 261203, "26.2", dimension, a));
            try (var one = CanvasProtection.admitUnprotectedRegion(registry, root, 261203, "26.2", dimension, free);
                 var two = CanvasProtection.admitUnprotectedRegion(registry, root, 261203, "26.2", dimension,
                         new CanvasGeometry(128, 128, 144, 144))) {
                refuses(() -> CanvasProtection.admitUnprotectedRegion(registry, root, 261203, "26.2", dimension, free));
                refuses(() -> CanvasProtection.admitCreation(registry, root, 261203, "26.2", dimension, free));
            }
            refuses(() -> CanvasProtection.admitUnprotectedRegion(registry, root, 261204, "26.2", dimension, free));
            try (var released = registry.tryAcquireExclusive().orElseThrow()) {
                // Failed regional discovery must release ownership.
            }
            var sharedBoundary = new CanvasGeometry(-512, -509, -511, -508);
            if (discovered.overlaps(dimension, sharedBoundary)
                    || !discovered.overlapsChunks(dimension, sharedBoundary)
                    || discovered.overlapsChunks("minecraft:the_nether", sharedBoundary)) {
                throw new AssertionError("chunk protection must preserve dimension and negative boundary semantics");
            }
            refuses(() -> CanvasProtection.admitCreation(registry, root, 261203, "26.2", dimension, sharedBoundary));
            refuses(() -> CanvasProtection.admitUnprotectedRegion(registry, root, 261203, "26.2", dimension, sharedBoundary));
            try (var held = CanvasProtection.admitCreation(registry, root, 261203, "26.2",
                    dimension, new CanvasGeometry(-528, -512, -512, -496))) {
                // A neighboring chunk that does not intersect protected chunks remains admissible.
            }
            refuses(() -> CanvasProtection.admitCreation(registry, root, 261204, "26.2", dimension, free));
            try (var held = CanvasProtection.admitCreation(registry, root, 261203, "26.2", dimension, free)) {
                refuses(() -> CanvasProtection.admitCreation(registry, root, 261203, "26.2", dimension, free));
                if (registry.tryAcquire(dimension, free).isPresent())
                    throw new AssertionError("creation admission released before caller completion");
            }
            try (var regional = registry.tryAcquire(dimension, free).orElseThrow()) {
                refuses(() -> CanvasProtection.admitCreation(registry, root, 261203, "26.2", dimension, free));
            }
            try (var held = CanvasProtection.admitCreation(registry, root, 261203, "26.2", dimension, free)) {
                // Failed admissions and completed operations must not leak leases.
            }
            // A failed or interrupted creation must block subsequent admissions even
            // after its in-memory lease is released.
            var interrupted = root.resolve("interrupted-admission");
            try {
                try (var held = CanvasProtection.admitCreation(registry, root, 261203, "26.2", dimension, free)) {
                    CanvasCreationCheckpoint.begin(interrupted, new CanvasCreationCheckpoint.Spec(
                            dimension, 261203, "26.2", free, profile, false));
                }
                refuses(() -> CanvasProtection.admitCreation(registry, root, 261203, "26.2", dimension,
                        new CanvasGeometry(128, 128, 144, 144)));
                try (var released = registry.tryAcquireExclusive().orElseThrow()) {
                    // Failed discovery must not leak its exclusive lease.
                }
            } finally {
                cleanCheckpoint(interrupted);
            }
            refuses(() -> CanvasProtection.discover(root, 261204, "26.2"));
            refuses(() -> CanvasProtection.discover(root, 261203, "wrong-version"));
            Files.writeString(unexpected, "unknown inventory entry");
            refuses(() -> CanvasProtection.discover(root, 261203, "26.2"));
            Files.delete(unexpected);
            Files.write(second.resolve("creation.saved"), new byte[] {0}, StandardOpenOption.APPEND);
            refuses(() -> CanvasProtection.discover(root, 261203, "26.2"));
        } finally {
            Files.deleteIfExists(unexpected);
            cleanCheckpoint(first);
            cleanCheckpoint(second);
            Files.delete(root);
        }
    }

    private static void testOperationLeases() {
        var registry = new net.oceancanvas.v2.operation.CanvasOperationLeases();
        var bounds = new CanvasGeometry(-16, -16, -8, -8);
        var sharedChunk = new CanvasGeometry(-8, -8, 0, 0);
        var adjacentChunk = new CanvasGeometry(0, -16, 16, 0);
        var dimension = "minecraft:overworld";
        var first = registry.tryAcquire(dimension, bounds).orElseThrow();
        try (first;
             var adjacent = registry.tryAcquire(dimension, adjacentChunk).orElseThrow();
             var otherDimension = registry.tryAcquire("minecraft:the_nether", bounds).orElseThrow()) {
            if (registry.tryAcquire(dimension, bounds).isPresent()
                    || registry.tryAcquire(dimension, sharedChunk).isPresent()) {
                throw new AssertionError("overlapping operation admitted");
            }
        }
        try (var replacement = registry.tryAcquire(dimension, sharedChunk).orElseThrow()) {
            first.close();
            if (registry.tryAcquire(dimension, bounds).isPresent()) {
                throw new AssertionError("stale lease close released replacement");
            }
        }
        try (var released = registry.tryAcquire(dimension, bounds).orElseThrow()) {
            // Closing the replacement must allow admission again.
        }
    }

    private static void testExclusiveOperationLeases() {
        var registry = new net.oceancanvas.v2.operation.CanvasOperationLeases();
        var bounds = new CanvasGeometry(-16, -16, 0, 0);
        var distant = new CanvasGeometry(32, 32, 48, 48);
        var dimension = "minecraft:overworld";
        try (var regional = registry.tryAcquire("minecraft:the_nether", bounds).orElseThrow()) {
            if (registry.tryAcquireExclusive().isPresent()) {
                throw new AssertionError("exclusive operation admitted during regional lease");
            }
        }
        var first = registry.tryAcquireExclusive().orElseThrow();
        try (first) {
            if (registry.tryAcquireExclusive().isPresent()
                    || registry.tryAcquire(dimension, distant).isPresent()
                    || registry.tryAcquire("minecraft:the_nether", bounds).isPresent()) {
                throw new AssertionError("exclusive lease failed to block world-wide admission");
            }
        }
        try (var replacement = registry.tryAcquireExclusive().orElseThrow()) {
            first.close();
            if (registry.tryAcquireExclusive().isPresent()
                    || registry.tryAcquire(dimension, bounds).isPresent()) {
                throw new AssertionError("stale exclusive close released replacement");
            }
        }
        try (var regional = registry.tryAcquire(dimension, bounds).orElseThrow()) {
            if (registry.tryAcquireExclusive().isPresent()) {
                throw new AssertionError("exclusive admission ignored replacement regional lease");
            }
        }
        try (var released = registry.tryAcquireExclusive().orElseThrow()) {
            // All prior leases have closed.
        }
    }

    private static void testConcurrentAdmission() throws IOException {
        var registry = new net.oceancanvas.v2.operation.CanvasOperationLeases();
        var bounds = new CanvasGeometry(-16, -16, 0, 0);
        var start = new java.util.concurrent.CountDownLatch(1);
        var attempted = new java.util.concurrent.CountDownLatch(2);
        var winners = new java.util.concurrent.atomic.AtomicInteger();
        var pool = java.util.concurrent.Executors.newFixedThreadPool(2);
        try {
            java.util.concurrent.Callable<Void> exclusive = () -> {
                start.await();
                var lease = registry.tryAcquireExclusive();
                if (lease.isPresent()) winners.incrementAndGet();
                attempted.countDown();
                try (var held = lease.orElse(null)) {
                    if (!attempted.await(10, java.util.concurrent.TimeUnit.SECONDS))
                        throw new AssertionError("regional admission did not finish");
                }
                return null;
            };
            java.util.concurrent.Callable<Void> regional = () -> {
                start.await();
                var lease = registry.tryAcquire("minecraft:overworld", bounds);
                if (lease.isPresent()) winners.incrementAndGet();
                attempted.countDown();
                try (var held = lease.orElse(null)) {
                    if (!attempted.await(10, java.util.concurrent.TimeUnit.SECONDS))
                        throw new AssertionError("exclusive admission did not finish");
                }
                return null;
            };
            var a = pool.submit(exclusive);
            var b = pool.submit(regional);
            start.countDown();
            a.get(15, java.util.concurrent.TimeUnit.SECONDS);
            b.get(15, java.util.concurrent.TimeUnit.SECONDS);
            if (winners.get() != 1) throw new AssertionError("concurrent admission must have exactly one winner");
            try (var released = registry.tryAcquireExclusive().orElseThrow()) {
                // Both contenders have completed and released their leases.
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("admission test interrupted", e);
        } catch (java.util.concurrent.ExecutionException | java.util.concurrent.TimeoutException e) {
            throw new AssertionError("concurrent admission test failed", e);
        } finally {
            pool.shutdownNow();
        }
    }

    private static void testConcurrentRegionalAdmission() throws IOException {
        var registry = new net.oceancanvas.v2.operation.CanvasOperationLeases();
        var start = new java.util.concurrent.CountDownLatch(1);
        var attempted = new java.util.concurrent.CountDownLatch(2);
        var pool = java.util.concurrent.Executors.newFixedThreadPool(2);
        var winners = new java.util.concurrent.atomic.AtomicInteger();
        try {
            java.util.function.Function<CanvasGeometry, java.util.concurrent.Callable<Void>> contender = bounds -> () -> {
                start.await();
                var lease = registry.tryAcquire("minecraft:overworld", bounds);
                if (lease.isPresent()) winners.incrementAndGet();
                attempted.countDown();
                try (var held = lease.orElse(null)) {
                    if (!attempted.await(10, java.util.concurrent.TimeUnit.SECONDS))
                        throw new AssertionError("regional contender timed out");
                }
                return null;
            };
            var a = pool.submit(contender.apply(new CanvasGeometry(-16, -16, -8, -8)));
            var b = pool.submit(contender.apply(new CanvasGeometry(-8, -8, 0, 0)));
            start.countDown();
            a.get(15, java.util.concurrent.TimeUnit.SECONDS);
            b.get(15, java.util.concurrent.TimeUnit.SECONDS);
            if (winners.get() != 1) throw new AssertionError("shared chunk must have exactly one concurrent owner");
            try (var released = registry.tryAcquireExclusive().orElseThrow()) {
                // Neither contender may leak its lease.
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("regional admission test interrupted", e);
        } catch (java.util.concurrent.ExecutionException | java.util.concurrent.TimeoutException e) {
            throw new AssertionError("regional admission test failed", e);
        } finally {
            pool.shutdownNow();
        }
    }

    private static void cleanCheckpoint(Path directory) throws IOException {
        for (String name : new String[] {"creation.intent.tmp", "creation.intent", "creation.saved.tmp",
                "creation.saved", "creation.lock"}) {
            Files.deleteIfExists(directory.resolve(name));
        }
        Files.deleteIfExists(directory);
    }

    @FunctionalInterface
    private interface IoAction {
        void run() throws IOException;
    }

    private static void refuses(IoAction action) {
        try {
            action.run();
        } catch (IOException expected) {
            return;
        }
        throw new AssertionError("ambiguous creation checkpoint was accepted");
    }
}
