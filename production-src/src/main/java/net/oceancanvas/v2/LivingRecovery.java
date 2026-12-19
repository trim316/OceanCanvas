package net.oceancanvas.v2;

import java.util.*;
import java.util.zip.*;
import java.io.*;
import java.nio.file.*;
import java.security.*;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.ItemStackWithSlot;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.storage.*;
import static java.nio.charset.StandardCharsets.UTF_8;

final class LivingRecovery {
    static ZipFile open(MinecraftServer server,String name)throws Exception{
        return open(server,name,false);
    }
    static ZipFile open(MinecraftServer server,String name,boolean studio)throws Exception{
        if(!name.matches("[a-zA-Z0-9_-]{1,48}"))throw new IOException("Invalid source");
        var zip=new ZipFile(Path.of("oceancanvas-donors",name+".zip").toFile());
        try{
            var dir=server.getWorldPath(LevelResource.ROOT).resolve("oceancanvas-native");
            int depth=studio?0:NativeCanvas.session().expansion.depth;
            for(int i=0;i<=depth;i++){
                String key=i==0?"":"expansion-"+i+"/";
                byte[] saved=TerrainTransfer.read(zip,RegionJob.DIR+key+"creation.saved",4096);
                if(!Arrays.equals(saved,Files.readAllBytes(dir.resolve(key+"creation.saved")))||
                   !Arrays.equals(saved,TerrainTransfer.read(zip,RegionJob.DIR+key+"creation.intent",4096)))throw new IOException("Different world");
            }
            if(!studio)for(String key:List.of(ChunkJob.PENDING,RegionJob.JOB,"expand-"+(depth+1)+".txt"))
                if(zip.getEntry(RegionJob.DIR+key)!=null)throw new IOException("Incomplete or different source");
            return zip;
        }catch(Exception e){zip.close();throw e;}
    }
    static UUID uuid(CompoundTag tag)throws IOException{
        var raw=tag.getIntArray("UUID").orElseThrow();
        if(raw.length!=4)throw new IOException("Missing UUID");
        return UUIDUtil.uuidFromIntArray(raw);
    }
    static MessageDigest digest(String[] args,int n)throws Exception{
        var d=MessageDigest.getInstance("SHA-256");
        d.update(NativeCanvas.session().completedIdentity());
        d.update(Arrays.toString(Arrays.copyOf(args,n)).getBytes(UTF_8));
        return d;
    }
    static String inventory(MinecraftServer server,String[] args)throws Exception{
        if(args.length!=3&&args.length!=4)throw new IOException("inventory SOURCE playerUUID [confirmation]");
        UUID id=UUID.fromString(args[2]);
        var player=server.getPlayerList().getPlayer(id);
        if(player==null||!player.isAlive()||player.containerMenu!=player.inventoryMenu||
            !player.containerMenu.getCarried().isEmpty())throw new IOException("Player must be online with menus closed and empty cursor");
        String path="players/data/"+id+".dat";
        CompoundTag donor;
        try(var zip=open(server,args[1])){
            donor=NbtIo.readCompressed(new ByteArrayInputStream(TerrainTransfer.read(zip,path,16000000)),NbtAccounter.create(32000000));
        }
        var live=TagValueOutput.createWithContext(ProblemReporter.DISCARDING,server.registryAccess());
        player.saveWithoutId(live);
        var current=live.buildResult();
        if(!uuid(donor).equals(id))throw new IOException("Player mismatch");
        var digest=digest(args,3);
        var input=TagValueInput.create(ProblemReporter.DISCARDING,server.registryAccess(),donor);
        var equipment=donor.contains("equipment")?input.read("equipment",EntityEquipment.CODEC).orElseThrow():new EntityEquipment();
        digest.update(donor.getCompoundOrEmpty("equipment").toString().getBytes(UTF_8));
        digest.update(current.getCompoundOrEmpty("equipment").toString().getBytes(UTF_8));
        int stacks=0;
        for(String key:List.of("Inventory","EnderItems")){
            var list=donor.getList(key).orElseThrow();
            var slots=new HashSet<Integer>();
            for(var item:input.listOrEmpty(key,ItemStackWithSlot.CODEC)){
                int slot=item.slot();
                boolean valid=key.equals("EnderItems")?slot>=0&&slot<27:slot>=0&&slot<36;
                if(!valid||!slots.add(slot)||item.stack().isEmpty())throw new IOException("Invalid inventory slot");
                stacks++;
            }
            if(slots.size()!=list.size())throw new IOException("Unsupported stack");
            digest.update(list.toString().getBytes(UTF_8));
            digest.update(current.getListOrEmpty(key).toString().getBytes(UTF_8));
        }
        String token=HexFormat.of().formatHex(digest.digest()).substring(0,32);
        if(args.length==3)return "Replace inventory and ender chest for "+id+" with "+stacks+" stacks. Confirm "+token;
        if(!token.equals(args[3]))throw new IOException("Stale inventory");
        var tx=RecoveryTransaction.begin(server,Set.of(path,path+"_old"));
        try{
            player.getInventory().load(input.listOrEmpty("Inventory",ItemStackWithSlot.CODEC));
            player.getEnderChestInventory().fromSlots(input.listOrEmpty("EnderItems",ItemStackWithSlot.CODEC));
            for(var slot:EquipmentSlot.VALUES)if(slot!=EquipmentSlot.MAINHAND)player.setItemSlot(slot,equipment.get(slot).copy());
            player.getInventory().setChanged();
            player.inventoryMenu.broadcastFullState();
            server.getPlayerList().saveAll();
            var saved=NbtIo.readCompressed(server.getWorldPath(LevelResource.ROOT).resolve(path),NbtAccounter.create(32000000));
            for(String key:List.of("Inventory","EnderItems"))if(!saved.getListOrEmpty(key).equals(donor.getListOrEmpty(key)))
                throw new IOException("Inventory verification failed");
            if(!saved.getCompoundOrEmpty("equipment").equals(donor.getCompoundOrEmpty("equipment")))throw new IOException("Equipment verification failed");
            tx.commit();
        }catch(Exception failure){server.halt(false);throw failure;}
        return "Inventory saved "+stacks;
    }
    static ListTag records(byte[] bytes,int slot)throws IOException{
        var b=java.nio.ByteBuffer.wrap(bytes);
        int loc=b.getInt(slot*4);
        if(loc==0)return new ListTag();
        int offset=(loc>>>8)*4096;
        if(offset<8192||offset>bytes.length-5||bytes[offset+4]!=2)throw new IOException("Invalid entity region");
        int size=b.getInt(offset);
        if(size<=1||size>bytes.length-offset-4||size>(loc&255)*4096-4)throw new IOException("Invalid entity record");
        try(var in=new DataInputStream(new InflaterInputStream(new ByteArrayInputStream(bytes,offset+5,size-1)))){
            return NbtIo.read(in,NbtAccounter.create(16000000)).getList("Entities").orElseThrow();
        }
    }
    static void collect(CompoundTag tag,Set<UUID> ids)throws IOException{
        if(!ids.add(uuid(tag)))throw new IOException("Duplicate entity UUID");
        for(var child:tag.getListOrEmpty("Passengers"))collect(child.asCompound().orElseThrow(),ids);
    }
    static void conflicts(CompoundTag tag,Set<UUID> ids)throws IOException{
        if(ids.contains(uuid(tag)))throw new IOException("Entity already saved in this world");
        for(var child:tag.getListOrEmpty("Passengers"))conflicts(child.asCompound().orElseThrow(),ids);
    }
    static String entities(MinecraftServer server,String[] args)throws Exception{
        return entities(server,args,false);
    }
    static String entities(MinecraftServer server,String[] args,boolean studio)throws Exception{
        if(args.length!=6&&args.length!=7)throw new IOException("entities SOURCE minCX minCZ maxCX maxCZ [confirmation]");
        int x=Integer.parseInt(args[2]),z=Integer.parseInt(args[3]),u=Integer.parseInt(args[4]),w=Integer.parseInt(args[5]);
        if(x< -625||z< -625||u>624||w>624||x>u||z>w)throw new IOException("Invalid area");
        var level=studio?StudioCanvas.level(server):server.overworld();
        var digest=digest(args,6);
        if(studio)digest.update(NativeCanvas.session().secondary.identity().getBytes(UTF_8));
        var targets=new ArrayList<Entity>();
        var ids=new HashSet<UUID>();
        try(var zip=open(server,args[1],studio)){
            for(int rz=z>>5;rz<=w>>5;rz++)for(int rx=x>>5;rx<=u>>5;rx++){
                String file=(studio?"dimensions/oceancanvas/studio":"dimensions/minecraft/overworld")+"/entities/r."+rx+"."+rz+".mca";
                if(zip.getEntry(file)==null||zip.getEntry(file).getSize()==0)continue;
                byte[] bytes=TerrainTransfer.read(zip,file,128*1024*1024);
                for(int i=0;i<1024;i++){
                    int cx=rx*32+i%32,cz=rz*32+i/32;
                    if(cx<x||cx>u||cz<z||cz>w)continue;
                    for(var record:records(bytes,i)){
                        var tag=record.asCompound().orElseThrow();
                        var group=new HashSet<UUID>();
                        collect(tag,group);
                        var input=TagValueInput.create(ProblemReporter.DISCARDING,level.registryAccess(),tag);
                        var entity=EntityType.loadEntityRecursive(input,level,EntitySpawnReason.LOAD,EntityProcessor.NOP);
                        if(entity==null)throw new IOException("Unknown entity");
                        for(var e:entity.getPassengersAndSelf().toList()){
                            var pos=e.chunkPosition();
                            if(!group.remove(e.getUUID())||!ids.add(e.getUUID())||e instanceof net.minecraft.world.entity.player.Player||
                               pos.x()<x||pos.x()>u||pos.z()<z||pos.z()>w||level.getChunkSource().getChunkNow(pos.x(),pos.z())==null||
                               NativeCanvas.geometry(level).coverage(pos.x(),pos.z())!=CanvasGeometry.Coverage.FULL||
                               (studio?NativeCanvas.session().secondary.restricted(pos.x(),pos.z()):NativeCanvas.session().restricted(pos.getMinBlockX(),pos.getMinBlockZ())))throw new IOException("Unsafe entity group");
                            for(var dimension:server.getAllLevels())if(dimension.getEntity(e.getUUID())!=null)throw new IOException("Entity already loaded");
                        }
                        if(!group.isEmpty())throw new IOException("Incomplete passengers");
                        digest.update(tag.toString().getBytes(UTF_8));targets.add(entity);
                    }
                }
            }
        }
        if(targets.isEmpty())throw new IOException("No saved entities");
        String token=HexFormat.of().formatHex(digest.digest()).substring(0,32);
        if(args.length==6)return "Restore "+ids.size()+" entities with original UUIDs. Confirm "+token;
        if(!args[6].equals(token))throw new IOException("Stale entities");
        if(!server.saveEverything(true,true,true))throw new IOException("Cannot flush entities");
        try(var files=Files.walk(server.getWorldPath(LevelResource.ROOT).resolve("dimensions"))){
            for(var p:files.filter(f->f.getParent().endsWith("entities")&&f.toString().endsWith(".mca")).toList()){
                if(Files.size(p)==0)continue;
                if(Files.size(p)>128L*1024*1024)throw new IOException("Entity storage too large");
                var bytes=Files.readAllBytes(p);
                for(int i=0;i<1024;i++)for(var t:records(bytes,i))conflicts(t.asCompound().orElseThrow(),ids);
            }
        }
        var tx=RecoveryTransaction.begin(server,RecoveryTransaction.regions(x,z,u,w,false,studio));
        try{
            for(var e:targets)if(!level.tryAddFreshEntityWithPassengers(e))throw new IOException("Spawn failed");
            if(!server.saveEverything(true,true,true))throw new IOException("Entity save failed");
            tx.commit();
        }catch(Exception failure){server.halt(false);throw failure;}
        return "Entities saved "+ids.size();
    }
}
