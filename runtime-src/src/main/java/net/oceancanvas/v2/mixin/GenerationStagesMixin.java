package net.oceancanvas.v2.mixin;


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
import net.oceancanvas.v2.NativeCanvas;
import net.oceancanvas.v2.OceanStructures;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ChunkStatusTasks.class)
abstract class GenerationStagesMixin {
    @Inject(method = "generateStructureStarts", at = @At("HEAD"), cancellable = true)
    private static void oceancanvas$starts(WorldGenContext context, ChunkStep step,
            StaticCache2D<GenerationChunkHolder> cache, ChunkAccess chunk,
            CallbackInfoReturnable<CompletableFuture<ChunkAccess>> result) {
        if (!OceanStructures.interior(context.level(),chunk.getPos())) return;
        OceanStructures.starts(context,chunk);
        context.level().onStructureStartsAvailable(chunk);
        result.setReturnValue(CompletableFuture.completedFuture(chunk));
    }

    // Preserve crossing starts for the exterior. Remove fully enclosed vanilla
    // starts before reference generation so /locate cannot target erased builds.
    @Inject(method="generateStructureStarts", at=@At(value="INVOKE", target="Lnet/minecraft/server/level/ServerLevel;onStructureStartsAvailable(Lnet/minecraft/world/level/chunk/ChunkAccess;)V"))
    private static void oceancanvas$edgeStarts(WorldGenContext context, ChunkStep step,
            StaticCache2D<GenerationChunkHolder> cache, ChunkAccess chunk,
            CallbackInfoReturnable<CompletableFuture<ChunkAccess>> result) {
        if (!NativeCanvas.inCanvas(context.level(),chunk.getPos())
                || OceanStructures.interior(context.level(),chunk.getPos())) return;
        var area=NativeCanvas.geometry(context.level());
        var keep=new java.util.HashMap<>(chunk.getAllStarts());
        keep.values().removeIf(start -> {
            if (!start.isValid()) return true;
            var box=start.getBoundingBox();
            return area.contains(box.minX(),box.minZ()) && area.contains(box.maxX(),box.maxZ());
        });
        chunk.setAllStarts(keep);
    }

    @Inject(method = "generateBiomes", at = @At("HEAD"), cancellable = true)
    private static void oceancanvas$biomes(WorldGenContext context, ChunkStep step,
            StaticCache2D<GenerationChunkHolder> cache, ChunkAccess chunk,
            CallbackInfoReturnable<CompletableFuture<ChunkAccess>> result) {
        if (!OceanStructures.interior(context.level(),chunk.getPos())) return;
        NativeCanvas.fillOcean(context.level(),chunk);
        result.setReturnValue(CompletableFuture.completedFuture(chunk));
    }

    @Inject(method = "generateNoise", at = @At("HEAD"), cancellable = true)
    private static void oceancanvas$noise(WorldGenContext context, ChunkStep step,
            StaticCache2D<GenerationChunkHolder> cache, ChunkAccess chunk,
            CallbackInfoReturnable<CompletableFuture<ChunkAccess>> result) {
        if (!NativeCanvas.usesNativeTerrain(context.level(), chunk.getPos())) return;
        if (!(context.generator() instanceof NoiseBasedChunkGenerator)
                || !NativeOceanGeneration.install(chunk, NativeCanvas.geometry(context.level()), NativeCanvas.PLAN,
                        true, false)) {
            throw new IllegalStateException("Native noise admission failed at " + chunk.getPos());
        }

        result.setReturnValue(CompletableFuture.completedFuture(chunk));
    }

    @Inject(method = {"generateSurface", "generateCarvers", "generateSpawn"},
            at = @At("HEAD"), cancellable = true)
    private static void oceancanvas$skipVanillaTerrain(WorldGenContext context, ChunkStep step,
            StaticCache2D<GenerationChunkHolder> cache, ChunkAccess chunk,
            CallbackInfoReturnable<CompletableFuture<ChunkAccess>> result) {
        if (NativeCanvas.usesNativeTerrain(context.level(), chunk.getPos())) {

            result.setReturnValue(CompletableFuture.completedFuture(chunk));
        }
    }

    @Redirect(method = "generateFeatures", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/world/level/chunk/ChunkGenerator;applyBiomeDecoration("
            + "Lnet/minecraft/world/level/WorldGenLevel;Lnet/minecraft/world/level/chunk/ChunkAccess;"
            + "Lnet/minecraft/world/level/StructureManager;)V"))
    private static void oceancanvas$decorate(ChunkGenerator generator, WorldGenLevel region,
            ChunkAccess chunk, StructureManager structures) {
        if (NativeCanvas.usesNativeTerrain(region.getLevel(), chunk.getPos())) {
            OceanStructures.decorate(generator,region,chunk,structures);
        } else {
            generator.applyBiomeDecoration(region, chunk, structures);
        }
    }

    @Inject(method = "light", at = @At("HEAD"))
    private static void oceancanvas$finish(WorldGenContext context, ChunkStep step,
            StaticCache2D<GenerationChunkHolder> cache, ChunkAccess chunk,
            CallbackInfoReturnable<CompletableFuture<ChunkAccess>> result) {
        NativeCanvas.beforeLight(context.level(), chunk);
    }
}
