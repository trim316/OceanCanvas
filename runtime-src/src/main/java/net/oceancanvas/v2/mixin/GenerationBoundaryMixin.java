package net.oceancanvas.v2.mixin;


import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import org.spongepowered.asm.mixin.Unique;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.ChunkPos;
import net.oceancanvas.v2.NativeCanvas;
import net.oceancanvas.v2.SculkScope;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(WorldGenRegion.class)
abstract class GenerationBoundaryMixin {


    @Unique private boolean oceancanvas$reported;

    // Sculk probes neighbors beyond the chunks reserved by the FEATURES step.
    // Treat only those off-limits canvas cells as a solid, dry stop. Neither
    // fetch the neighbor chunk nor write a barrier into the world.
    @Unique
    private boolean oceancanvas$stopSculk(BlockPos pos) {
        var region=(WorldGenRegion)(Object)this;
        if(region.isWithinWriteZone(pos)||SculkScope.CURRENT.get()!=region)return false;
        var level=region.getLevel();
        boolean stop=NativeCanvas.inCanvas(level,ChunkPos.containing(pos))
                &&NativeCanvas.geometry(level).contains(pos.getX(),pos.getZ());
        if(stop&&!oceancanvas$reported){
            oceancanvas$reported=true;
            org.slf4j.LoggerFactory.getLogger("OceanCanvas").info("Bounded sculk probe {} {} -> {}",
                level.dimension().identifier(),region.getCenter(),ChunkPos.containing(pos));
        }
        return stop;
    }

    @Inject(method="getBlockState",at=@At("HEAD"),cancellable=true)
    private void oceancanvas$sculkBlock(BlockPos pos,CallbackInfoReturnable<BlockState> result){
        if(oceancanvas$stopSculk(pos))result.setReturnValue(Blocks.BEDROCK.defaultBlockState());
    }

    @Inject(method="getFluidState",at=@At("HEAD"),cancellable=true)
    private void oceancanvas$sculkFluid(BlockPos pos,CallbackInfoReturnable<FluidState> result){
        if(oceancanvas$stopSculk(pos))result.setReturnValue(Fluids.EMPTY.defaultFluidState());
    }

    @Inject(method = "ensureCanWrite", at = @At("HEAD"), cancellable = true)
    private void oceancanvas$protectCanvas(BlockPos pos, CallbackInfoReturnable<Boolean> result) {
        var region = (WorldGenRegion) (Object) this;
        var target = ChunkPos.containing(pos);
        if (!target.equals(region.getCenter()) && NativeCanvas.usesNativeTerrain(region.getLevel(), target)) {
            result.setReturnValue(false);
        }
    }
}
