package net.oceancanvas.v2.mixin;

import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.storage.RegionStorageInfo;
import net.oceancanvas.v2.NativeCanvas;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MinecraftServer.class)
abstract class StorageFailureMixin {
    @Inject(method={"reportChunkLoadFailure","reportChunkSaveFailure"},at=@At("HEAD"))
    private void oceancanvas$storageError(Throwable error, RegionStorageInfo info, ChunkPos pos, CallbackInfo ci) {
        NativeCanvas.ioFailure((MinecraftServer)(Object)this,error);
    }
}
