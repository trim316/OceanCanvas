package net.oceancanvas.v2.mixin;

import java.io.IOException;
import java.nio.file.Path;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.storage.SavedDataStorage;
import net.oceancanvas.v2.NativeCanvas;
import net.oceancanvas.v2.SavedDataCommit;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(SavedDataStorage.class)
abstract class SavedDataCommitMixin {
    @WrapOperation(method="tryWrite",at=@At(value="INVOKE",target=
        "Lnet/minecraft/nbt/NbtIo;writeCompressed(Lnet/minecraft/nbt/CompoundTag;Ljava/nio/file/Path;)V"))
    private void oceancanvas$write(CompoundTag tag,Path path,Operation<Void> original)throws IOException{
        if(!NativeCanvas.enabled()||!SavedDataCommit.managed(path)){
            original.call(tag,path);
            return;
        }
        try{
            SavedDataCommit.replace(path,tmp->original.call(tag,tmp));
        }catch(IOException|RuntimeException failure){
            NativeCanvas.savedDataFailure(failure);
            throw failure;
        }
    }
}
