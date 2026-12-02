package net.oceancanvas.v2.live.mixin;


import net.minecraft.core.BlockPos;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.ChunkPos;
import net.oceancanvas.v2.live.LiveOceanFixture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(WorldGenRegion.class)
abstract class GenerationBoundaryMixin {
    @Inject(method = "ensureCanWrite", at = @At("HEAD"), cancellable = true)
    private void oceancanvas$protectCanvas(BlockPos pos, CallbackInfoReturnable<Boolean> result) {
        var region = (WorldGenRegion) (Object) this;
        if (LiveOceanFixture.usesNativeTerrain(region.getLevel(), ChunkPos.containing(pos))) {
            result.setReturnValue(false);
        }
    }
}
