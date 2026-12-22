package net.oceancanvas.v2;

import java.io.IOException;
import java.security.MessageDigest;
import java.util.*;
import it.unimi.dsi.fastutil.longs.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.chunk.*;
import net.minecraft.world.level.chunk.storage.SerializableChunkData;
import net.minecraft.world.level.levelgen.structure.*;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import static java.nio.charset.StandardCharsets.UTF_8;

final class RecoveryData {
    final Map<Structure,StructureStart> starts=new HashMap<>();
    final Map<Structure,LongSet> refs=new HashMap<>();
    final Map<BlockPos,BlockEntity> entities=new HashMap<>();
    final ChunkAccess.PackedTicks ticks;
    final ChunkPos pos;
    static void require(boolean ok,String why)throws IOException{
        if(!ok)throw new IOException(why);
    }
    RecoveryData(ServerLevel level,SerializableChunkData data,LevelChunkSection[] sections,MessageDigest digest)throws IOException{
        pos=data.chunkPos();
        var context=StructurePieceSerializationContext.fromLevel(level);
        var registry=level.registryAccess().lookupOrThrow(Registries.STRUCTURE);
        var raw=data.structureData();
        digest.update(raw.toString().getBytes(UTF_8));
        var tags=raw.getCompound("starts").orElseThrow();
        for(String id:tags.keySet()){
            var tag=tags.getCompound(id).orElseThrow();
            if("INVALID".equals(tag.getStringOr("id","")))continue;
            var start=StructureStart.load(context,tag,level.getSeed(),registry.getValue(net.minecraft.resources.Identifier.parse(id)));
            require(start!=null&&!start.getPieces().isEmpty()&&pos.equals(start.getChunkPos())&&
                id.equals(registry.getKey(start.getStructure()).toString())&&
                start.getPieces().size()==tag.getListOrEmpty("Children").size(),"Invalid structure start");
            starts.put(start.getStructure(),start);
        }
        var references=raw.getCompound("References").orElseThrow();
        for(String id:references.keySet()){
            var key=registry.get(Identifier.parse(id)).orElseThrow().value();
            refs.put(key,new LongOpenHashSet(references.getLongArray(id).orElseThrow()));
        }
        for(var tag:data.blockEntities()){
            var p=BlockEntity.getPosFromTag(pos,tag);
            check(p);
            var state=sections[(p.getY()+64)>>4].getBlockState(p.getX()&15,p.getY()&15,p.getZ()&15);
            var be=BlockEntity.loadStatic(p,state,tag.copy(),level.registryAccess());
            require(be!=null&&be.getType().isValid(state)&&entities.put(p,be)==null,"Invalid block entity");
            digest.update(tag.toString().getBytes(UTF_8));
        }
        ticks=data.packedTicks();
        for(var list:List.of(ticks.blocks(),ticks.fluids()))for(var tick:list){
            check(tick.pos());
            digest.update((tick.pos()+" "+tick.type()+" "+tick.priority()).getBytes(UTF_8));
        }
    }
    void check(BlockPos p)throws IOException{
        require((p.getX()>>4)==pos.x()&&(p.getZ()>>4)==pos.z()&&p.getY()>=-64&&p.getY()<320,"Metadata outside chunk");
    }
    static void validate(List<RecoveryData> data)throws IOException{
        Map<Long,RecoveryData> chunks=new HashMap<>();
        for(var c:data)chunks.put(c.pos.pack(),c);
        for(var c:data){
            for(var entry:c.entities.entrySet()){
                var state=entry.getValue().getBlockState();
                if(!(state.getBlock() instanceof ChestBlock)||state.getValue(ChestBlock.TYPE)==ChestType.SINGLE)continue;
                var p=entry.getKey().relative(ChestBlock.getConnectedDirection(state));
                var partner=chunks.get(ChunkPos.pack(p.getX()>>4,p.getZ()>>4));
                require(partner!=null&&partner.entities.containsKey(p),"Include both chest halves");
                var mate=partner.entities.get(p).getBlockState();
                require(mate.is(state.getBlock())&&mate.getValue(ChestBlock.TYPE)!=ChestType.SINGLE&&
                    p.relative(ChestBlock.getConnectedDirection(mate)).equals(entry.getKey()),"Invalid paired chest");
            }
            for(var e:c.refs.entrySet())for(long key:e.getValue())
                require(chunks.containsKey(key)&&chunks.get(key).starts.containsKey(e.getKey()),"Include the complete referenced structure");
            for(var e:c.starts.entrySet()){
                var b=e.getValue().getBoundingBox();
                require(b.getXSpan()<=256&&b.getZSpan()<=256,"Oversized structure");
                for(int x=b.minX()>>4;x<=b.maxX()>>4;x++)for(int z=b.minZ()>>4;z<=b.maxZ()>>4;z++){
                    var part=chunks.get(ChunkPos.pack(x,z));
                    require(part!=null&&part.refs.getOrDefault(e.getKey(),LongSets.EMPTY_SET).contains(c.pos.pack()),
                        "Include every structure chunk and reference");
                }
            }
        }
    }
    void install(ServerLevel level,LevelChunk c){
        c.setAllStarts(starts);
        c.setAllReferences(refs);
        for(var e:entities.entrySet()){
            level.removeBlockEntity(e.getKey());
            c.addAndRegisterBlockEntity(e.getValue());
            level.getChunkSource().blockChanged(e.getKey());
        }
        var box=new BoundingBox(pos.getMinBlockX(),-64,pos.getMinBlockZ(),pos.getMaxBlockX(),319,pos.getMaxBlockZ());
        level.getBlockTicks().clearArea(box);
        level.getFluidTicks().clearArea(box);
        long now=level.getGameTime();
        for(var tick:ticks.blocks())level.getBlockTicks().schedule(tick.unpack(now,level.nextSubTickCount()));
        for(var tick:ticks.fluids())level.getFluidTicks().schedule(tick.unpack(now,level.nextSubTickCount()));
        c.markUnsaved();
    }
}
