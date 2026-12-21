package net.oceancanvas.mod.mixin;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The server shares templates across level workers. Keep vanilla filtering and ordering. */
@Mixin(StructureTemplate.Palette.class)
abstract class PaletteCacheMixin {
    @Shadow @Final @Mutable
    private Map<Block, List<StructureTemplate.StructureBlockInfo>> cache;

    @Inject(method="<init>", at=@At("RETURN"))
    private void oceanCanvas$parallelLookups(CallbackInfo ci) {
        cache = new ConcurrentHashMap<>(cache);
    }
}
