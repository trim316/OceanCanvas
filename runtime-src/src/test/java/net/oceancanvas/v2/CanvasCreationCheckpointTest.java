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
        var root = Files.createTempDirectory("oceancanvas-v2-checkpoint-");
        var stagedDirectory = root.resolve("interrupted");
        var completedDirectory = root.resolve("completed");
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
            try (var channel = FileChannel.open(completedDirectory.resolve("creation.lock"), StandardOpenOption.WRITE);
                    var lock = channel.lock()) {
                refuses(checkpoint::acknowledgeSave);
                refuses(checkpoint::savedIdentity);
            }
            CanvasCreationCheckpoint.resume(completedDirectory, spec).acknowledgeSave();
            checkpoint.acknowledgeSave();
            CanvasCreationCheckpoint.requireSaved(completedDirectory, spec);
            var exported=checkpoint.savedIdentity();
            exported[0]^=1;
            if (java.util.Arrays.equals(exported, checkpoint.savedIdentity()))
                throw new AssertionError("repair identity must be a defensive copy");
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
            var differentSeed = new CanvasCreationCheckpoint.Spec("minecraft:overworld", 261202, "26.2", geometry, profile, false);
            refuses(() -> CanvasCreationCheckpoint.requireSaved(completedDirectory, differentSeed));
            refuses(() -> CanvasCreationCheckpoint.resume(completedDirectory, differentSeed));
            for(int i=1;i<=7;i++) {
                var changed=new CanvasCreationCheckpoint.Spec("minecraft:overworld",261203,"26.2",geometry,profile,false,i);
                refuses(() -> CanvasCreationCheckpoint.resume(completedDirectory, changed));
            }

            var receipt = completedDirectory.resolve("creation.saved");
            var receiptStage = completedDirectory.resolve("creation.saved.tmp");
            Files.writeString(receiptStage, "ambiguous save");
            refuses(() -> CanvasCreationCheckpoint.requireSaved(completedDirectory, spec));
            refuses(checkpoint::acknowledgeSave);
            refuses(checkpoint::savedIdentity);
            Files.delete(receiptStage);
            Files.write(receipt, new byte[] { 0 }, StandardOpenOption.APPEND);
            refuses(() -> CanvasCreationCheckpoint.requireSaved(completedDirectory, spec));
            refuses(checkpoint::acknowledgeSave);
            refuses(checkpoint::savedIdentity);
        } finally {
            cleanCheckpoint(stagedDirectory);
            cleanCheckpoint(completedDirectory);
            Files.delete(root);
        }
        System.out.println("CanvasCreationCheckpointTest PASS");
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
