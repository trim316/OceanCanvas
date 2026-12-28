package net.oceancanvas.v2;

import java.io.IOException;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;
import net.minecraft.nbt.*;
import net.oceancanvas.v2.RegionJob.Region;
import static java.nio.charset.StandardCharsets.UTF_8;

/** Additive import of saved Overworld protections. Never executes old operations. */
final class LegacySafeguards {
    private final CanvasGeometry area;
    private ChunkFootprint precise;
    private final Set<Region> targets=new HashSet<>();
    private int stores,zones,inactive,structures,polygons;
    private long budget=10_000_000;

    LegacySafeguards(CanvasGeometry area){this.area=area;}
    Set<Region> targets(){return Set.copyOf(targets);}

    void rectangle(long x,long z,long lastX,long lastZ)throws IOException{
        if(precise!=null){precise.rectangle(x,z,lastX,lastZ);return;}
        if(x>lastX||z>lastZ)throw new IOException("Inverted historical bounds");
        x=Math.max(x,area.minX());z=Math.max(z,area.minZ());
        lastX=Math.min(lastX,area.maxXExclusive()-1L);
        lastZ=Math.min(lastZ,area.maxZExclusive()-1L);
        if(precise!=null){precise.rectangle(x,z,lastX,lastZ);return;}
        if(x>lastX||z>lastZ)return;
        int left=(int)(x>>9),top=(int)(z>>9),right=(int)(lastX>>9),bottom=(int)(lastZ>>9);
        budget-=(long)(right-left+1)*(bottom-top+1);
        if(budget<0)throw new IOException("Too many overlapping protection records");
        for(int j=top;j<=bottom;j++)for(int i=left;i<=right;i++)targets.add(new Region(i,j));
    }

    private static int number(CompoundTag tag,String key)throws IOException{
        if(!(tag.get(key) instanceof IntTag))throw new IOException("Missing or invalid "+key);
        return tag.getIntOr(key,0);
    }
    private static ListTag list(CompoundTag tag,String key,boolean required)throws IOException{
        if(!required && !tag.contains(key))return new ListTag();
        return tag.getList(key).orElseThrow(()->new IOException("Invalid "+key));
    }
    private void bounds(CompoundTag box)throws IOException{
        rectangle(number(box,"minX"),number(box,"minZ"),number(box,"maxX"),number(box,"maxZ"));
    }
    private void zone(CompoundTag zone)throws IOException{
        if(!(zone.get("protectedNow") instanceof ByteTag))throw new IOException("Missing protection flag");
        if(!zone.getBooleanOr("protectedNow",false)){inactive++;return;}
        zones++;
        if(precise!=null && zone.contains("shapeVertices")){
            int[] points=zone.getIntArray("shapeVertices").orElse(null);
            if(points==null){
                var vertices=list(zone,"shapeVertices",true);
                points=new int[vertices.size()];
                for(int i=0;i<points.length;i++){
                    if(!(vertices.get(i) instanceof IntTag point))throw new IOException("Invalid polygon");
                    points[i]=point.intValue();
                }
            }
            if(points.length!=0){precise.polygon(points);return;}
        }
        var runs=list(zone,"chunkRuns",false);
        if(!runs.isEmpty()){
            for(var entry:runs){
                var run=entry.asCompound().orElseThrow();
                long z=number(run,"z");
                rectangle(number(run,"minX")*16L,z*16,number(run,"maxX")*16L+15,z*16+15);
            }
            return;
        }
        // NBT may encode a homogeneous list of longs as a LongArrayTag.
        if(zone.contains("chunks")){
            var chunks=zone.getLongArray("chunks").orElse(null);
            if(chunks!=null){
                if(chunks.length>0){for(long key:chunks)chunk(key);return;}
            }else{
                var entries=list(zone,"chunks",true);
                if(!entries.isEmpty()){
                    for(var entry:entries){
                        if(!(entry instanceof LongTag value))throw new IOException("Invalid packed chunk");
                        chunk(value.longValue());
                    }
                    return;
                }
            }
        }
        if(zone.contains("shapeVertices"))polygons++;
        bounds(zone.getCompound("bounds").orElseThrow());
    }
    private void chunk(long key)throws IOException{
        long x=(int)key,z=(int)(key>>>32);
        rectangle(x*16,z*16,x*16+15,z*16+15);
    }
    private void decode(CompoundTag data,boolean players)throws IOException{
        if(players){
            for(var row:list(data,"zones",true))zone(row.asCompound().orElseThrow());
        }else{
            for(var row:list(data,"protectedRegions",true)){
                bounds(row.asCompound().orElseThrow());structures++;
            }
            for(String group:List.of("pendingOriginalProtections","pendingRevalidations","relocatedStructures"))
                for(var row:list(data,group,false)){
                    bounds(row.asCompound().orElseThrow().getCompound("bounds").orElseThrow());structures++;
                }
        }
    }

    private void read(Path world,String directory,String name,MessageDigest digest)throws Exception{
        Path file=world.resolve(directory).resolve(name+".dat");
        for(Path p=file.getParent();!p.equals(world);p=p.getParent()){
            if(Files.isSymbolicLink(p))throw new IOException("Linked historical directory");
        }
        if(Files.notExists(file,LinkOption.NOFOLLOW_LINKS))return;
        if(!Files.isRegularFile(file,LinkOption.NOFOLLOW_LINKS)||Files.size(file)>64_000_000)
            throw new IOException("Invalid historical database");
        String hash=RecoveryTransaction.hash(file);
        var raw=NbtIo.readCompressed(file,NbtAccounter.create(128_000_000)).getCompound("data").orElseThrow();
        if(!hash.equals(RecoveryTransaction.hash(file)))throw new IOException("Historical store changed");
        digest.update((directory+"/"+name+"="+hash).getBytes(UTF_8));
        decode(raw,name.equals("player_zones"));
        stores++;
    }

    static String run(Path root,String[] args,net.minecraft.commands.CommandSourceStack src)throws Exception{
        var session=NativeCanvas.session();
        var area=NativeCanvas.geometry();
        var plan=new LegacySafeguards(area);
        var digest=MessageDigest.getInstance("SHA-256");
        digest.update(session.completedIdentity());
        if(args.length>=2 && args[1].equals("precise")){
            plan.precise=new ChunkFootprint(area);
            digest.update((byte)1);
            args=Arrays.copyOfRange(args,1,args.length);
        }
        var revision=session.protection.revision();
        digest.update((area.toString()+revision).getBytes(UTF_8));
        for(String dir:List.of("data/oceancanvas","dimensions/minecraft/overworld/data/oceancanvas"))
            for(String file:List.of("player_zones","protected_regions"))
                plan.read(root.getParent().getParent(),dir,file,digest);
        if(plan.stores==0)return "No saved Overworld protection records";
        if(plan.precise!=null){
            var mask=plan.precise.mask;
            mask.andNot(session.protection.precise().copy());
            var whole=session.protection.locks();
            for(int i=mask.nextSetBit(0);i>=0;i=mask.nextSetBit(i+1)){
                int x=i%1250-625,z=i/1250-625;
                var region=new Region(x>>5,z>>5);
                if(whole.contains(region))mask.clear(i);else plan.targets.add(region);
            }
            if(mask.isEmpty())return "No additional chunk locks";
            String token=HexFormat.of().formatHex(digest.digest(mask.toByteArray())).substring(0,32);
            if(args.length==1)return "Add "+mask.cardinality()+" chunk locks in "+plan.targets.size()+" regions. Confirm "+token;
            if(args.length==4 && args[1].equals("check")){
                int x=Integer.parseInt(args[2]),z=Integer.parseInt(args[3]);
                return "Chunk "+x+" "+z+" "+(session.protection.lockedChunk(x,z)?"locked":ChunkJob.has(mask,x,z)?"proposed":"not proposed");
            }
            if(args.length==2 && args[1].equals("map") && src.getPlayer()!=null){
                int half=(area.radius()+511)/512;
                char[] cells=new char[4*half*half];Arrays.fill(cells,'.');
                for(var r:plan.targets)cells[(r.z()+half)*2*half+r.x()+half]='P';
                ManagerNetwork.reply(src,false,"Precise "+mask.cardinality()+" "+token,true,new String(cells));
                return "";
            }
            if(args.length!=3||!args[1].equals("confirm")||!args[2].equals(token))
                throw new IOException("Stale chunk protection preview");
            session.protection.addChunks(mask,revision);
            return "Added "+mask.cardinality()+" historical chunk locks";
        }
        plan.targets.removeAll(session.protection.locks());
        var rows=plan.targets.stream().map(Region::toString).sorted().toList();
        if(rows.isEmpty())return "No additional region locks";
        String token=HexFormat.of().formatHex(digest.digest(rows.toString().getBytes(UTF_8))).substring(0,32);
        if(args.length==2 && args[1].equals("map") && src.getPlayer()!=null){
            int half=(area.radius()+511)/512;
            char[] mask=new char[4*half*half];
            Arrays.fill(mask,'.');
            for(var r:plan.targets)mask[(r.z()+half)*2*half+r.x()+half]='P';
            ManagerNetwork.reply(src,false,"Safeguards "+token,true,new String(mask));
            return "";
        }
        if(args.length==1)return "Add "+rows.size()+" whole 512x512 locks. Active zones "+plan.zones+
            ", inactive "+plan.inactive+", structure boxes "+plan.structures+", possible polygon envelopes "+
            plan.polygons+". List with safeguards list 1. Confirm "+token;
        if(args.length==3&&args[1].equals("list")){
            int page=Integer.parseInt(args[2]);
            int pages=(rows.size()+11)/12;
            if(page<1||page>pages)throw new IOException("Page outside preview");
            return "Region X Z "+page+"/"+pages+" "+rows.subList((page-1)*12,Math.min(page*12,rows.size()));
        }
        if(args.length!=3||!args[1].equals("confirm")||!args[2].equals(token))
            throw new IOException("Stale safeguards preview");
        session.protection.update(area,plan.targets,revision,"protect","");
        return "Added "+rows.size()+" historical region locks";
    }
}
