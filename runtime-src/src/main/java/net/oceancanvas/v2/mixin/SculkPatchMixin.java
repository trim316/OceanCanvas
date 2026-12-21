package net.oceancanvas.v2.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.SculkPatchFeature;
import net.minecraft.world.level.levelgen.feature.configurations.SculkPatchConfiguration;
import net.oceancanvas.v2.SculkScope;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(SculkPatchFeature.class)
abstract class SculkPatchMixin {
    @WrapMethod(method="place")
    private boolean oceancanvas$scope(FeaturePlaceContext<SculkPatchConfiguration> context,Operation<Boolean> original){
        if(!(context.level() instanceof WorldGenRegion region))return original.call(context);
        var prior=SculkScope.CURRENT.get();
        SculkScope.CURRENT.set(region);
        try{return original.call(context);}
        finally{
            if(prior==null)SculkScope.CURRENT.remove();
            else SculkScope.CURRENT.set(prior);
        }
    }
}
