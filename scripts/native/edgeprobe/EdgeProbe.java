package test.edge;

import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.util.RandomSource;
import net.minecraft.util.valueproviders.ConstantInt;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.SculkPatchFeature;
import net.minecraft.world.level.levelgen.feature.configurations.SculkPatchConfiguration;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Test mod only. Exercise vanilla's initial neighbor read high above any terrain. */
@Mixin(ChunkGenerator.class)
abstract class EdgeProbe {
    @Inject(method="applyBiomeDecoration",at=@At("HEAD"))
    private void probe(WorldGenLevel level, ChunkAccess chunk, StructureManager structures, CallbackInfo ci){
        if(!(level instanceof WorldGenRegion region)||
                !region.getLevel().dimension().identifier().toString().equals("oceancanvas:canvas_ruby"))return;
        var center=region.getCenter();
        if(center.z()!=0||(center.x()!=2&&center.x()!=4))return;
        var target=new BlockPos((center.x()-2)*16+8,250,8);
        if(region.isWithinWriteZone(target))throw new AssertionError("Expected distance two");
        System.out.println("SCULK PROBE "+center+" to "+target);
        var config=new SculkPatchConfiguration(1,1,1,1,1,ConstantInt.of(0),0);
        var feature=new SculkPatchFeature(SculkPatchConfiguration.CODEC);
        boolean placed=feature.place(new FeaturePlaceContext<>(Optional.empty(),region,(ChunkGenerator)(Object)this,
            RandomSource.create(1234),target,config));
        if(placed)throw new AssertionError("Unexpected placement");
        if(!region.getBlockState(new BlockPos(center.x()*16,250,0)).isAir())throw new AssertionError("Local read");
        System.out.println("SCULK LOCAL PASS "+center);
    }
}
