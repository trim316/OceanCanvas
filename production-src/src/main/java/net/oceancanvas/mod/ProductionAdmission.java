package net.oceancanvas.mod;

import java.io.IOException;
import java.nio.file.*;
import java.util.List;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;
import net.oceancanvas.mod.config.OceanCanvasConfig;

/** Never enable the historical automatic flattener in a pre-existing unrelated save. */
final class ProductionAdmission {
    static void admit(MinecraftServer server) {
        Path root=server.getWorldPath(LevelResource.ROOT);
        var config=OceanCanvasConfig.get();
        String expected="26.2\n"+server.getWorldGenSettings().options().seed()+"\n"
            +config.centerX()+" "+config.centerZ()+" "+config.canvasSize()+"\n";
        Path marker=root.resolve("oceancanvas-production.intent");
        try {
            for(String dir:List.of("oceancanvas-native","oceancanvas-core"))
                if(!Files.notExists(root.resolve(dir),LinkOption.NOFOLLOW_LINKS))
                    throw new IOException("Another writer owns this world");
            if(Files.isRegularFile(marker,LinkOption.NOFOLLOW_LINKS)) {
                if(Files.size(marker)>256 || !expected.equals(Files.readString(marker)))
                    throw new IOException("Mismatched production settings");
                return;
            }
            // 26.2 writes the initial level.dat before SERVER_STARTING on a fresh save.
            Path players=root.resolve("players");
            if(Files.exists(players)) try(var entries=Files.walk(players)) {
                if(entries.anyMatch(p -> !Files.isDirectory(p,LinkOption.NOFOLLOW_LINKS))) throw new IOException("Existing player data");
            }
            for(String dir:List.of("dimensions","region","entities","poi","playerdata","level.dat_old","data/minecraft/forced_chunks.dat"))
                if(!Files.notExists(root.resolve(dir),LinkOption.NOFOLLOW_LINKS))
                    throw new IOException("Production mode requires a new world");
            Files.writeString(marker,expected,StandardOpenOption.CREATE_NEW);
        } catch(IOException error) {
            throw new IllegalStateException("Production admission refused",error);
        }
    }
}
