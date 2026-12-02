package net.oceancanvas.v2;

import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import net.oceancanvas.v2.operation.CanvasCreationCheckpoint;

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
            try (var channel = FileChannel.open(completedDirectory.resolve("creation.lock"), StandardOpenOption.WRITE);
                    var lock = channel.lock()) {
                refuses(checkpoint::acknowledgeSave);
            }
            checkpoint.acknowledgeSave();
            checkpoint.acknowledgeSave();
            CanvasCreationCheckpoint.requireSaved(completedDirectory, spec);
            var differentSeed = new CanvasCreationCheckpoint.Spec("minecraft:overworld", 261202, "26.2", geometry, profile, false);
            refuses(() -> CanvasCreationCheckpoint.requireSaved(completedDirectory, differentSeed));

            var receipt = completedDirectory.resolve("creation.saved");
            var receiptStage = completedDirectory.resolve("creation.saved.tmp");
            Files.writeString(receiptStage, "ambiguous save");
            refuses(() -> CanvasCreationCheckpoint.requireSaved(completedDirectory, spec));
            refuses(checkpoint::acknowledgeSave);
            Files.delete(receiptStage);
            Files.write(receipt, new byte[] { 0 }, StandardOpenOption.APPEND);
            refuses(() -> CanvasCreationCheckpoint.requireSaved(completedDirectory, spec));
            refuses(checkpoint::acknowledgeSave);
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
