package oceancanvas.tests;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.world.level.chunk.status.ChunkStatus;

/** Fixture only. Build a vanilla reference ring on an isolated fresh Fabric server. */
public final class ExteriorOrder implements ModInitializer {
    public void onInitialize() {
        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            var world=server.overworld();
            int count=0;
            for(int x=-16;x<16;x++) for(int z=-16;z<16;z++) {
                if(x!=-16 && z!=-16 && x!=15 && z!=15) continue;
                var chunk=world.getChunk(x,z);
                if(!chunk.isLightCorrect() || chunk.getPersistedStatus()!=ChunkStatus.FULL)
                    throw new IllegalStateException("Incomplete reference");
                count++;
            }
            if(!server.saveEverything(true,true,true)) throw new IllegalStateException("Save failed");
            System.out.println("REFERENCE RING SAVED "+count);
            server.halt(false);
        });
    }
}
