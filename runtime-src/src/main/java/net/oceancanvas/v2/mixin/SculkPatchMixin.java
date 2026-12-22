package net.oceancanvas.v2.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.levelgen.feature.SculkPatchFeature;
import net.oceancanvas.v2.SculkScope;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(SculkPatchFeature.class)
abstract class SculkPatchMixin {
    @WrapMethod(method="place")
    private boolean oceancanvas$scope(net.minecraft.world.level.WorldGenLevel level,net.minecraft.world.level.chunk.ChunkGenerator generator,net.minecraft.util.RandomSource random,net.minecraft.core.BlockPos origin,Operation<Boolean> original){
        if(!(level instanceof WorldGenRegion region))return original.call(level,generator,random,origin);
        var prior=SculkScope.CURRENT.get();
        SculkScope.CURRENT.set(region);
        try{return original.call(level,generator,random,origin);}
        finally{
            if(prior==null)SculkScope.CURRENT.remove();
            else SculkScope.CURRENT.set(prior);
        }
    }
}
