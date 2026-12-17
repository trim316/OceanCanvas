package net.oceancanvas.v2;

import java.util.*;
import java.nio.file.*;
import java.io.IOException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** Small synchronous repairs inside a single loaded chunk. No region-file access. */
final class LivePatch {
    record Change(BlockPos pos,BlockState before,BlockState after){}
    static String run(CommandSourceStack src,Path root,String[] args)throws Exception{
        if(args.length!=7&&args.length!=8)throw new IOException("live x y z endX endY endZ [token]");
        int x=Integer.parseInt(args[1]),y=Integer.parseInt(args[2]),z=Integer.parseInt(args[3]);
        int u=Integer.parseInt(args[4]),v=Integer.parseInt(args[5]),w=Integer.parseInt(args[6]);
        var level=src.getServer().overworld();
        var session=NativeCanvas.session();
        if(src.getLevel()!=level||x>u||y>v||z>w||y< -64||v>319||(x>>4)!=(u>>4)||(z>>4)!=(w>>4)||
            (u-x+1)*(w-z+1)*(v-y+1)>4096||!NativeCanvas.geometry().contains(x,z)||!NativeCanvas.geometry().contains(u,w)||
            session.restricted(x,z))throw new IOException("Select up to 4096 blocks in one unlocked canvas chunk");
        var c=level.getChunkSource().getChunkNow(x>>4,z>>4);
        if(c==null||!NativeCanvas.usesNativeTerrain(level,c.getPos())||!c.getBlockEntities().isEmpty()||
           !c.getAllReferences().isEmpty()||!c.getAllStarts().isEmpty()||
           !level.getEntities((net.minecraft.world.entity.Entity)null,new AABB(x,y,z,u+1,v+1,w+1).inflate(1)).isEmpty())
            throw new IOException("Unloaded, occupied or structure chunk");
        List<Change> changes=new ArrayList<>();
        StringBuilder journal=new StringBuilder();
        for(var p:BlockPos.betweenClosed(x,y,z,u,v,w)){
            var before=c.getBlockState(p);
            var after=switch(NativeCanvas.PLAN.at(p.getY())){
                case STONE->Blocks.STONE;
                case BEDROCK->Blocks.BEDROCK;
                case FLOOR->Blocks.SAND;
                case WATER->Blocks.WATER;
                case AIR->Blocks.AIR;
            };
            if(before.equals(after.defaultBlockState()))continue;
            if(before.hasBlockEntity()||before.is(Blocks.BEDROCK)||before.is(Blocks.NETHER_PORTAL)||before.is(Blocks.END_PORTAL)||before.is(Blocks.MOVING_PISTON))throw new IOException("Unsafe block");
            changes.add(new Change(p.immutable(),before,after.defaultBlockState()));
            journal.append(p.toShortString()).append(" ").append(before).append(" -> ").append(after).append("\n");
        }
        if(Maintenance.ownsScan())throw new IOException("Scheduled scan active");
        if(changes.isEmpty())return "Already canvas";
        String token=UUID.nameUUIDFromBytes((Arrays.toString(session.completedIdentity())+journal).getBytes(java.nio.charset.StandardCharsets.UTF_8)).toString();
        if(args.length==7)return "Replace "+changes.size()+" blocks including edits. Confirm "+token;
        if(!args[7].equals(token))throw new IOException("Stale preview");
        var path=root.resolve("live-"+UUID.randomUUID()+".txt");
        Expansion.publish(path,journal.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
        int done=0;
        try{
            for(var edit:changes){
                if(!level.getBlockState(edit.pos).equals(edit.before)||!level.setBlock(edit.pos,edit.after,2|16|32))
                    throw new IOException("Block changed");
                done++;
            }
            if(!src.getServer().saveEverything(true,true,true))throw new IOException("Save failed");
        }catch(Exception failure){
            while(done>0){var edit=changes.get(--done);level.setBlock(edit.pos,edit.before,2|16|32);}
            throw failure;
        }
        return "Live canvas applied "+done;
    }
}
