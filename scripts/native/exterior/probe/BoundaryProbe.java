package oceancanvas.edgeaudit;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.ProtoChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets="net.oceancanvas.v2.PartialEdge", remap=false)
abstract class BoundaryProbe {
    @Unique private static final ThreadLocal<List<Object>> evidence=new ThreadLocal<>();
    @Unique private static boolean outside(int x,int z) {
        return x < -250 || z < -250 || x >= 250 || z >= 250;
    }
    @Unique private static List<Object> capture(ProtoChunk chunk) {
        var states=new ArrayList<Object>();
        int bx=chunk.getPos().getMinBlockX(),bz=chunk.getPos().getMinBlockZ();
        var cursor=new BlockPos.MutableBlockPos();
        for(int x=bx;x<bx+16;x++) for(int z=bz;z<bz+16;z++)
            if(outside(x,z)) for(int y=-64;y<320;y++)
                states.add(chunk.getBlockState(cursor.set(x,y,z)));
        for(int x=bx;x<bx+16;x+=4) for(int z=bz;z<bz+16;z+=4)
            if(outside(x,z)||outside(x+3,z+3)) for(int y=-64;y<320;y+=4)
                states.add(chunk.getNoiseBiome(x>>2,y>>2,z>>2));
        return states;
    }
    @Inject(method="apply",at=@At("HEAD"))
    private static void before(ServerLevel world, ProtoChunk chunk,@Coerce Object bounds,@Coerce Object plan,CallbackInfo ci) {
        evidence.set(capture(chunk));
    }
    @Inject(method="apply",at=@At("RETURN"))
    private static void after(ServerLevel world, ProtoChunk chunk,@Coerce Object bounds,@Coerce Object plan,CallbackInfo ci) {
        var snapshot=evidence.get();
        evidence.remove();
        if(!snapshot.equals(capture(chunk))) throw new IllegalStateException("Exterior changed "+chunk.getPos());
        System.out.println("BOUNDARY_UNCHANGED "+chunk.getPos()+" "+snapshot.size());
    }
}
