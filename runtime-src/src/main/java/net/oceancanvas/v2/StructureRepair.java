package net.oceancanvas.v2;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import java.io.IOException;
import java.nio.file.Path;
import java.util.*;
import net.minecraft.commands.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.*;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

/** Explicit admin-only recovery. Ordinary generation and world loading never invoke this. */
final class StructureRepair {
    record Change(BlockPos pos, BlockState old, BlockState replacement, CompoundTag entity) {}
    record Plan(BlockPos anchor, String type, List<Change> changes, int occupied) {}
    record Preview(String owner, String token, long expires, Plan plan) {}
    private Preview pending;

    static LiteralArgumentBuilder<CommandSourceStack> command() {
        return Commands.literal("repair").requires(NativeCanvas::admin)
            .then(Commands.literal("preview")
                .then(Commands.argument("x",IntegerArgumentType.integer(-10000,9999))
                .then(Commands.argument("y",IntegerArgumentType.integer(-64,319))
                .then(Commands.argument("z",IntegerArgumentType.integer(-10000,9999))
                .executes(c -> NativeCanvas.session().repair.preview(c.getSource(),new BlockPos(
                    IntegerArgumentType.getInteger(c,"x"),IntegerArgumentType.getInteger(c,"y"),
                    IntegerArgumentType.getInteger(c,"z"))))))))
            .then(Commands.literal("confirm")
                .then(Commands.argument("token",StringArgumentType.word())
                .executes(c -> NativeCanvas.session().repair.confirm(c.getSource(),
                        StringArgumentType.getString(c,"token")))));
    }

    private static String owner(CommandSourceStack src) {
        return src.getEntity()==null ? "server:"+src.getTextName() : src.getEntity().getUUID().toString();
    }

    Preview previewFor(CommandSourceStack source) {
        return pending!=null && pending.owner.equals(owner(source)) && pending.expires>System.nanoTime()?pending:null;
    }

    int preview(CommandSourceStack source, BlockPos anchor) {
        pending=null;
        try {
            var plan=plan(source,anchor);
            var token=UUID.randomUUID().toString().substring(0,12);
            if (!plan.changes.isEmpty()) pending=new Preview(owner(source),token,
                    System.nanoTime()+120_000_000_000L,plan);
            source.sendSuccess(()->Component.literal("OceanCanvas "+plan.type+" missing="+plan.changes.size()
                +" occupied differences="+plan.occupied+". Existing solids and inventories stay in place."
                +(plan.changes.isEmpty() ? "" : " Within 120s use /oceancanvas repair confirm "+token)),false);
            return 1;
        } catch(Exception e) {return fail(source,e);}
    }

    int confirm(CommandSourceStack source, String token) {
        try {
            var preview=pending;
            if(preview==null || !preview.owner.equals(owner(source)) || !preview.token.equals(token)
                    || System.nanoTime()-preview.expires>0) throw new IOException("Preview required or expired");
            pending=null;
            var plan=plan(source,preview.plan.anchor);
            if(!preview.plan.equals(plan)) throw new IOException("Repair changed. Preview again.");
            var world=source.getServer().overworld();
            var entities=new HashMap<BlockPos,BlockEntity>();
            for (var change:plan.changes) if(change.entity!=null) {
                var entity=BlockEntity.loadStatic(change.pos,change.replacement,change.entity.copy(),world.registryAccess());
                if(entity==null || !entity.getType().isValid(change.replacement))
                    throw new IOException("Invalid chest data "+change.pos);
                entities.put(change.pos,entity);
            }
            List<Change> written=new ArrayList<>();
            try {
                for (var change:plan.changes) {
                    var pos=change.pos;
                    if(world.getBlockState(pos)!=change.old || world.getBlockEntity(pos)!=null)
                        throw new IOException("Occupied during repair "+pos);
                    if(!world.setBlock(pos,change.replacement,Block.UPDATE_SKIP_ALL_SIDEEFFECTS | Block.UPDATE_CLIENTS))
                        throw new IOException("Write refused "+pos);
                    written.add(change);
                    if(entities.containsKey(pos)) {
                        world.setBlockEntity(entities.get(pos));
                        entities.get(pos).setChanged();
                    }
                }
                for(var change:written) if(world.getBlockState(change.pos)!=change.replacement
                        || (change.entity!=null && world.getBlockEntity(change.pos)!=entities.get(change.pos)))
                    throw new IOException("Readback failed "+change.pos);
            } catch(Exception failure) {
                for (var change:written.reversed()) {
                    world.removeBlockEntity(change.pos);
                    world.setBlock(change.pos,change.old,Block.UPDATE_SKIP_ALL_SIDEEFFECTS | Block.UPDATE_CLIENTS);
                }
                throw failure;
            }
            if(!source.getServer().saveEverything(true,true,true) || !NativeCanvas.session().storageHealthy())
                throw new IOException("Writes applied but save unconfirmed. Stop and inspect the save.");
            source.sendSuccess(()->Component.literal("OceanCanvas repaired "+plan.type+" blocks="
                    +written.size()+" chests="+entities.size()+" preserved="+plan.occupied),true);
            return written.size();
        } catch(Exception e) {return fail(source,e);}
    }

    private static Plan plan(CommandSourceStack source, BlockPos pos) throws IOException {
        var session=NativeCanvas.session();
        byte[] identity=session.completedIdentity();
        var world=source.getServer().overworld();
        if(source.getLevel()!=world || !NativeCanvas.geometry().contains(pos.getX(),pos.getZ()))
            throw new IOException("Choose an Overworld position inside the completed canvas");
        world.getChunkAt(pos);
        var registry=world.registryAccess().lookupOrThrow(Registries.STRUCTURE);
        for(var key:List.of(BuiltinStructures.OCEAN_MONUMENT,BuiltinStructures.SHIPWRECK)) {
            var start=world.structureManager().getStructureAt(pos,registry.getOrThrow(key).value());
            if(!start.isValid()) continue;
            var box=start.getBoundingBox();
            if(!OceanStructures.interior(world,start.getChunkPos()) || box.getXSpan()>64
                    || box.getZSpan()>64 || box.getYSpan()>64
                    || !NativeCanvas.geometry().contains(box.minX(),box.minZ())
                    || !NativeCanvas.geometry().contains(box.maxX(),box.maxZ()))
                throw new IOException("Only fully contained native structures can be repaired");
            for(int rx=box.minX()>>9;rx<=box.maxX()>>9;rx++)
                for(int rz=box.minZ()>>9;rz<=box.maxZ()>>9;rz++)
                    if(session.restricted(rx*512,rz*512)) throw new IOException("Protected or restored region");
            String id=key.identifier().toString();
            Path backup=source.getServer().getServerDirectory().resolve("oceancanvas-repair.zip");
            try(var archive=new ArchivedChunks(world,backup,identity)) {
                var saved=archive.get(start.getChunkPos()).structures().getCompoundOrEmpty("starts").getCompoundOrEmpty(id);
                var live=start.createTag(StructurePieceSerializationContext.fromLevel(world),start.getChunkPos());
                if(!saved.getStringOr("id","").equals(id) || !live.getListOrEmpty("Children").equals(saved.getListOrEmpty("Children")))
                    throw new IOException("Structure pieces do not match the backup");
                var changes=new ArrayList<Change>();
                int occupied=0;
                for(int cx=box.minX()>>4;cx<=box.maxX()>>4;cx++)
                    for(int cz=box.minZ()>>4;cz<=box.maxZ()>>4;cz++) {
                        var chunk=world.getChunk(cx,cz);
                        var old=archive.get(chunk.getPos());
                        for(int y=box.minY();y<=box.maxY();y++) {
                            var section=old.sections().get(y>>4);
                            if(section==null)throw new IOException("Missing section");
                            for(int z=Math.max(box.minZ(),cz*16);z<=Math.min(box.maxZ(),cz*16+15);z++)
                                for(int x=Math.max(box.minX(),cx*16);x<=Math.min(box.maxX(),cx*16+15);x++) {
                                    var state=section.getBlockState(x&15,y&15,z&15);
                                    if(state.isAir() || state.is(Blocks.WATER) || state.is(Blocks.STONE)
                                            || state.is(Blocks.SAND) || state.is(Blocks.BEDROCK)) continue;
                                    var at=new BlockPos(x,y,z);
                                    var now=chunk.getBlockState(at);
                                    if(now==state) continue;
                                    if(!(now.isAir() || now.is(Blocks.WATER)) || chunk.getBlockEntity(at)!=null) {
                                        occupied++;
                                        continue;
                                    }
                                    var tag=old.entities().get(at);
                                    if(state.hasBlockEntity() != (tag!=null) || tag!=null &&
                                        (!state.is(Blocks.CHEST) || !tag.getStringOr("id","").equals("minecraft:chest")))
                                        throw new IOException("Unsupported or missing block entity at "+at);
                                    changes.add(new Change(at,now,state,tag));
                                }
                        }
                    }
                return new Plan(pos,id,List.copyOf(changes),occupied);
            }
        }
        throw new IOException("No monument or shipwreck contains that coordinate");
    }

    private static int fail(CommandSourceStack source,Exception e) {
        source.sendFailure(Component.literal("OceanCanvas repair refused: "+e.getMessage()));
        return 0;
    }
}
