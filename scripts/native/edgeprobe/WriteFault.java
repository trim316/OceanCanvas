package test.edge;

import java.io.IOException;
import java.nio.file.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Disposable fault-test world only, armed explicitly by run.py after startup. */
@Mixin(NbtIo.class)
abstract class WriteFault {
    @Inject(method="writeCompressed(Lnet/minecraft/nbt/CompoundTag;Ljava/nio/file/Path;)V",at=@At("HEAD"))
    private static void fail(CompoundTag tag,Path path,CallbackInfo ci)throws IOException{
        if(!path.getFileName().toString().startsWith(".oc-save-")||
            !path.getParent().toAbsolutePath().normalize().endsWith("overworld/data/minecraft")||
            !Files.exists(Path.of("inject-save-fault")))return;
        Files.write(path,new byte[]{31,-117,8});
        throw new IOException("OC test interrupted temporary write");
    }
}
