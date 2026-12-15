package net.oceancanvas.v2.mixin;


import net.minecraft.core.BlockPos;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.ChunkPos;
import net.oceancanvas.v2.NativeCanvas;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(WorldGenRegion.class)
abstract class GenerationBoundaryMixin {
    @Inject(method = "ensureCanWrite", at = @At("HEAD"), cancellable = true)
    private void oceancanvas$protectCanvas(BlockPos pos, CallbackInfoReturnable<Boolean> result) {
        var region = (WorldGenRegion) (Object) this;
        var target = ChunkPos.containing(pos);
        if (!target.equals(region.getCenter()) && NativeCanvas.usesNativeTerrain(region.getLevel(), target)) {
            result.setReturnValue(false);
        }
    }
}
