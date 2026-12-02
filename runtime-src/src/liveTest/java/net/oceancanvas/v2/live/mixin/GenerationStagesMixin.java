package net.oceancanvas.v2.live.mixin;


import java.util.concurrent.CompletableFuture;
import net.minecraft.server.level.GenerationChunkHolder;
import net.minecraft.util.StaticCache2D;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.status.ChunkStatusTasks;
import net.minecraft.world.level.chunk.status.ChunkStep;
import net.minecraft.world.level.chunk.status.WorldGenContext;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.oceancanvas.v2.nativegen.NativeOceanGeneration;
import net.oceancanvas.v2.live.LiveOceanFixture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ChunkStatusTasks.class)
abstract class GenerationStagesMixin {
    @Inject(method = "generateNoise", at = @At("HEAD"), cancellable = true)
    private static void oceancanvas$noise(WorldGenContext context, ChunkStep step,
            StaticCache2D<GenerationChunkHolder> cache, ChunkAccess chunk,
            CallbackInfoReturnable<CompletableFuture<ChunkAccess>> result) {
        if (!LiveOceanFixture.usesNativeTerrain(context.level(), chunk.getPos())) return;
        if (!(context.generator() instanceof NoiseBasedChunkGenerator)
                || !NativeOceanGeneration.install(chunk, LiveOceanFixture.geometry(), LiveOceanFixture.PLAN,
                        true, false)) {
            throw new IllegalStateException("Native noise admission failed at " + chunk.getPos());
        }
        LiveOceanFixture.recordInstallation(chunk.getPos());
        result.setReturnValue(CompletableFuture.completedFuture(chunk));
    }

    @Inject(method = {"generateSurface", "generateCarvers", "generateSpawn"},
            at = @At("HEAD"), cancellable = true)
    private static void oceancanvas$skipVanillaTerrain(WorldGenContext context, ChunkStep step,
            StaticCache2D<GenerationChunkHolder> cache, ChunkAccess chunk,
            CallbackInfoReturnable<CompletableFuture<ChunkAccess>> result) {
        if (LiveOceanFixture.usesNativeTerrain(context.level(), chunk.getPos())) {
            LiveOceanFixture.requireInstallation(chunk.getPos());
            result.setReturnValue(CompletableFuture.completedFuture(chunk));
        }
    }

    @Redirect(method = "generateFeatures", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/world/level/chunk/ChunkGenerator;applyBiomeDecoration("
            + "Lnet/minecraft/world/level/WorldGenLevel;Lnet/minecraft/world/level/chunk/ChunkAccess;"
            + "Lnet/minecraft/world/level/StructureManager;)V"))
    private static void oceancanvas$decorate(ChunkGenerator generator, WorldGenLevel region,
            ChunkAccess chunk, StructureManager structures) {
        if (LiveOceanFixture.usesNativeTerrain(region.getLevel(), chunk.getPos())) {
            LiveOceanFixture.requireInstallation(chunk.getPos());
        } else {
            generator.applyBiomeDecoration(region, chunk, structures);
        }
    }
}
