package net.oceancanvas.v2;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;
import java.security.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.nbt.*;
import net.oceancanvas.mod.project.OceanCanvasProjectData;
import net.oceancanvas.mod.project.OceanCanvasProjectData.RegionStage;
import net.oceancanvas.mod.project.OceanCanvasTerrainStateData;
import net.oceancanvas.mod.project.OceanCanvasTerrainStateData.TerrainState;
import static net.oceancanvas.v2.Projects.*;
import static java.nio.charset.StandardCharsets.UTF_8;

/** Import the supported overworld SavedData stores, retaining the original files. */
final class LegacyStores {
    static String run(MinecraftServer server,Path root,String[] args)throws Exception{
        var session=NativeCanvas.session();
        Path dir=root.getParent(),data=dir.getParent().resolve("dimensions/minecraft/overworld/data/oceancanvas");
        Path file=dir.resolve("projects-v1.json"),receipt=root.resolve("stores.migrated");
        if(Files.exists(receipt))return "Legacy stores already migrated";
        var project=OceanCanvasProjectData.get(server.overworld());
        var terrain=OceanCanvasTerrainStateData.get(server.overworld());
        if(!project.schemaSupportedForMutation()||!terrain.schemaSupportedForMutation())throw new IOException("Future schema");
        var digest=MessageDigest.getInstance("SHA-256");
        digest.update(session.completedIdentity());
        var backups=new ArrayList<Path>();
        for(String name:List.of("project_data","terrain_state")){
            var p=LegacyRecords.source(root,data,name);
            if(Files.notExists(p))continue;
            if(!Files.isRegularFile(p,LinkOption.NOFOLLOW_LINKS)||Files.size(p)>64000000)throw new IOException("Unsafe store");
            var raw=NbtIo.readCompressed(p,NbtAccounter.create(128000000)).getCompound("data").orElseThrow();
            if(!p.getParent().equals(data)){
                if(name.equals("project_data"))project=OceanCanvasProjectData.TYPE.codec().parse(NbtOps.INSTANCE,raw).getOrThrow();
                else terrain=OceanCanvasTerrainStateData.TYPE.codec().parse(NbtOps.INSTANCE,raw).getOrThrow();
            }
            int schema=raw.getIntOr("schema",1);
            if(schema<1||schema>(name.equals("project_data")?3:2))throw new IOException("Unknown schema");
            if(name.equals("project_data")&&raw.getListOrEmpty("regions").size()!=project.legacyRegions().size())
                throw new IOException("Project decode mismatch");
            if(name.equals("terrain_state")&&(!raw.getListOrEmpty("chunks").isEmpty()||!raw.getListOrEmpty("runs").isEmpty())&&terrain.explicitStateCount()==0)
                throw new IOException("Terrain decode mismatch");
            backups.add(p);
        }
        if(backups.isEmpty())throw new IOException("No historical stores");
        var area=NativeCanvas.geometry();
        var protection=session.protection;
        String grid=protection.grid(area,session.vanilla),zones=protection.zones(area);
        var book=Files.exists(file)?Projects.load(file):new Book(1,0,1,List.of(new Frame("Start",0,List.of(),0,grid,zones)));
        if(Files.exists(file))backups.add(file);
        for(var p:backups)digest.update(Files.readAllBytes(p));
        var items=new ArrayList<>(book.history().getFirst().items());
        int id=book.next(),active=book.history().getFirst().active();
        for(var r:project.legacyRegions()){
            items.add(new Item(id,Kind.PROJECT,r.regionName(),r.notes(),0,63,0,0,0,r.parsedStage()));
            if(r.regionName().equalsIgnoreCase(project.currentProject()))active=id;
            id++;
        }
        for(String name:new TreeSet<>(project.milestones()))
            items.add(new Item(id++,Kind.JOURNAL,name,"Legacy milestone",0,63,0,0,0,RegionStage.COMPLETE));
        Projects.validate(items);
        var locks=new HashSet<RegionJob.Region>();
        terrain.forEachExplicitState((k,state)->{
            if(state==TerrainState.CUSTOM_OR_MODIFIED||state==TerrainState.VANILLA){
                int x=(int)k,z=(int)(k>>>32);
                if(area.coverage(x,z)!=CanvasGeometry.Coverage.OUTSIDE)locks.add(new RegionJob.Region(x>>5,z>>5));
            }
        });
        locks.removeAll(protection.locks());
        digest.update((grid+zones+terrain.membershipFingerprint()+PlanChannel.JSON.toJson(items)).getBytes(UTF_8));
        String token=HexFormat.of().formatHex(digest.digest()).substring(0,32);
        if(args.length==1)return "Import "+(id-book.next())+" records, "+terrain.explicitStateCount()+" terrain entries, add "+locks.size()+" region locks. Confirm "+token;
        if(args.length!=2||!args[1].equals(token))throw new IOException("Stale import");
        Path backup=root.resolve("stores-"+UUID.randomUUID()+".zip");
        try(var out=new ZipOutputStream(Files.newOutputStream(backup,StandardOpenOption.CREATE_NEW))){
            for(Path p:backups){
                out.putNextEntry(new ZipEntry(p.getFileName().toString()));
                Files.copy(p,out);out.closeEntry();
            }
        }
        if(!locks.isEmpty())protection.update(area,locks,protection.revision(),"protect","");
        var history=new ArrayList<>(book.history());
        history.addFirst(new Frame("Legacy import",System.currentTimeMillis(),items,active,protection.grid(area,session.vanilla),zones));
        if(history.size()>32)history.removeLast();
        project.setDirty();terrain.setDirty();
        if(!server.saveEverything(true,true,true))throw new IOException("Store save refused");
        Projects.store(file,new Book(1,book.sequence()+1,id,history));
        Expansion.publish(receipt,(token+" "+backup.getFileName()).getBytes(UTF_8));
        return "Legacy stores migrated "+(id-book.next());
    }
}
