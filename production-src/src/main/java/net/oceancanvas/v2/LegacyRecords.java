package net.oceancanvas.v2;

import java.nio.file.*;
import java.util.*;
import java.io.*;
import java.security.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.nbt.*;
import net.oceancanvas.mod.project.*;
import com.mojang.serialization.JsonOps;
import static net.oceancanvas.v2.PlanChannel.JSON;
import static java.nio.charset.StandardCharsets.UTF_8;

/** Materialize historical records without overwriting the source databases. */
final class LegacyRecords {
    record Row(String store,String collection,int ordinal,Object data){}
    private final Set<RegionJob.Region> locks=new HashSet<>();
    private final MessageDigest digest;
    private final BufferedWriter writer;
    private String name;
    private int count;
    private LegacyRecords(BufferedWriter writer)throws Exception{
        this.writer=writer;digest=MessageDigest.getInstance("SHA-256");
    }
    private void rows(String collection,Iterable<?> records)throws IOException{
        int index=0;
        for(Object record:records){
            if(record instanceof OceanCanvasForeverWorldData.ProtectedBuild b&&
                NativeCanvas.geometry().coverage(b.chunkX(),b.chunkZ())!=CanvasGeometry.Coverage.OUTSIDE)
                locks.add(new RegionJob.Region(b.chunkX()>>5,b.chunkZ()>>5));
            String line=JSON.toJson(new Row(name,collection,index++,record));
            if(line.length()>8000000)throw new IOException("Record too large");
            writer.write(line);writer.newLine();count++;
        }
    }
    private void decode(ServerLevel level,CompoundTag raw)throws Exception{
        // Empty historical schemas must not generate new identities, timestamps or jobs.
        if(raw.keySet().stream().anyMatch(k->!k.equals("schema")))switch(name){
            case "operation_history" -> {
                var store=net.oceancanvas.mod.operation.OceanCanvasOperationHistoryData.TYPE.codec()
                    .parse(NbtOps.INSTANCE,raw).getOrThrow();
                rows("operations",store.recent());
            }
            case "harness_evidence" -> {
                var store=net.oceancanvas.mod.diagnostic.OceanCanvasHarnessData.TYPE.codec()
                    .parse(NbtOps.INSTANCE,raw).getOrThrow();
                rows("runs",store.recent());
            }
            case "job_scope_state","job_state","pregen_queue","pregen_recovery_journal",
                 "restore_job_state","player_zones","protected_regions" -> {
                // Group related fields in a searchable snapshot without reactivating old jobs.
                // fields() below retains each list entry even for stores larger than one row.
                var summary=new TreeMap<String,Object>();
                for(String key:raw.keySet()){
                    var value=raw.get(key);
                    if(value instanceof ListTag list)summary.put(key,list.size()+" records");
                    else if(value instanceof CompoundTag map)summary.put(key,map.keySet().size()+" fields");
                    else if(value instanceof NumericTag || value instanceof StringTag)
                        summary.put(key,NbtOps.INSTANCE.convertTo(JsonOps.INSTANCE,value));
                }
                rows("historicalState",List.of(summary));
            }
            case "atlas_routes" -> {
                var routes=raw.getListOrEmpty("routes");
                if(!routes.isEmpty()&&routes.get(0) instanceof CompoundTag){
                    rows("routes",routes.stream().map(t->NbtOps.INSTANCE.convertTo(JsonOps.INSTANCE,t)).toList());
                    break;
                }
                var store=OceanCanvasAtlasRouteData.TYPE.codec().parse(NbtOps.INSTANCE,raw).getOrThrow();
                rows("routes",store.routes());
            }
            case "boundary_canary" -> {
                var store=OceanCanvasBoundaryCanaryData.TYPE.codec().parse(NbtOps.INSTANCE,raw).getOrThrow();
                rows("recent",store.recent());
            }
            case "forever_world_data" -> {
                var store=OceanCanvasForeverWorldData.TYPE.codec().parse(NbtOps.INSTANCE,raw).getOrThrow();
                rows("prototypes",store.prototypes());
                rows("transitions",store.transitions());
                rows("protectedBuilds",store.protectedBuilds());
                rows("candidateEdits",store.candidateEdits());
                rows("worldObservations",store.worldObservations());
                rows("worldEvents",store.worldEvents());
                rows("designRevisions",store.designRevisions());
                rows("worldRelationships",store.worldRelationships());
                rows("worldClaims",store.worldClaims());
                rows("authorshipProvenance",store.authorshipProvenance());
                rows("intentResolutions",store.intentResolutions());
                rows("worldPolicies",store.worldPolicies());
            }
            case "forever_world_stewardship" -> {
                var store=OceanCanvasForeverWorldStewardshipData.TYPE.codec().parse(NbtOps.INSTANCE,raw).getOrThrow();
                rows("lineage",store.lineage());
                rows("heritage",store.heritage());
                rows("reserves",store.reserves());
                rows("frontiers",store.frontiers());
                rows("rehearsals",store.rehearsals());
                rows("assets",store.assets());
            }
            case "metadata_snapshots" -> {
                var store=OceanCanvasMetadataSnapshotData.TYPE.codec().parse(NbtOps.INSTANCE,raw).getOrThrow();
                rows("recent",store.recent());
            }
            case "p1w3_evidence" -> {
                var store=OceanCanvasP1W3Data.TYPE.codec().parse(NbtOps.INSTANCE,raw).getOrThrow();
                rows("chunks",store.chunks());
                rows("structures",store.structures());
                rows("recipes",store.recipes());
                rows("incidents",store.incidents());
                rows("deviations",store.deviations());
                rows("snapshots",store.snapshots());
                rows("recaps",store.recaps());
            }
            case "p1w4_stewardship" -> {
                var store=OceanCanvasP1W4Data.TYPE.codec().parse(NbtOps.INSTANCE,raw).getOrThrow();
                rows("scale",store.scale());
                rows("retirements",store.retirements());
                rows("reviews",store.reviews());
                rows("sessionPlans",store.sessionPlans());
                rows("storage",store.storage());
                rows("contexts",store.contexts());
                rows("maintenance",store.maintenance());
                rows("upgrades",store.upgrades());
            }
            case "p4_planning_data" -> {
                var store=OceanCanvasP4PlanningData.TYPE.codec().parse(NbtOps.INSTANCE,raw).getOrThrow();
                rows("artifacts",store.artifacts());
            }
            case "p5_pipeline_data" -> {
                var store=OceanCanvasP5PipelineData.TYPE.codec().parse(NbtOps.INSTANCE,raw).getOrThrow();
                rows("transforms",store.transforms());
                rows("recipes",store.recipes());
                rows("placements",store.placements());
                rows("quarantine",store.quarantine());
                rows("markerSchemas",store.markerSchemas());
            }
            case "pipeline_snapshots" -> {
                var store=OceanCanvasPipelineSnapshotData.TYPE.codec().parse(NbtOps.INSTANCE,raw).getOrThrow();
                rows("allRecords",store.allRecords());
            }
            case "plan_library" -> {
                var store=OceanCanvasPlanLibraryData.TYPE.codec().parse(NbtOps.INSTANCE,raw).getOrThrow();
                rows("groups",store.groups());
                rows("presets",store.presets());
                rows("bookmarks",store.bookmarks());
                rows("terrainAssets",store.terrainAssets());
                rows("referenceSets",store.referenceSets());
                rows("viewpoints",store.viewpoints());
            }
            case "planning_data" -> {
                var store=OceanCanvasPlanningData.TYPE.codec().parse(NbtOps.INSTANCE,raw).getOrThrow();
                rows("referenceLayers",store.referenceLayers());
                rows("objects",store.objects());
            }
            case "program_p6_p9" -> {
                var store=OceanCanvasProgramData.TYPE.codec().parse(NbtOps.INSTANCE,raw).getOrThrow();
                rows("entries",store.entries());
                rows("evidence",store.evidence());
            }
            case "project_data" -> {
                var store=OceanCanvasProjectData.TYPE.codec().parse(NbtOps.INSTANCE,raw).getOrThrow();
                rows("legacyRegions",store.legacyRegions());
                rows("templates",store.templates());
            }
            case "workspace_data" -> {
                var store=OceanCanvasWorkspaceData.TYPE.codec().parse(NbtOps.INSTANCE,raw).getOrThrow();
                // The historical loader stamps task updates with the current time.
                // Use persisted task fields so confirmation and edition IDs are stable.
                rows("tasks",raw.getListOrEmpty("tasks").stream().map(t->NbtOps.INSTANCE.convertTo(JsonOps.INSTANCE,t)).toList());
                rows("projects",store.projects());
                rows("journal",store.journal());
                rows("viewpoints",store.viewpoints());
                rows("atlasFeatures",store.atlasFeatures());
                rows("scenarios",store.scenarios());
                rows("nextSession",store.nextSession());
            }
            case "terrain_state" -> {
                rows("chunks",raw.getListOrEmpty("chunks").stream().map(t->NbtOps.INSTANCE.convertTo(JsonOps.INSTANCE,t)).toList());
                rows("runs",raw.getListOrEmpty("runs").stream().map(t->NbtOps.INSTANCE.convertTo(JsonOps.INSTANCE,t)).toList());
            }
            default -> throw new IOException("Unknown database");
        }
        fields(raw);
    }
    private void fields(CompoundTag raw)throws IOException{
        for(String field:new TreeSet<>(raw.keySet())){
            var value=raw.get(field);
            if(value instanceof ListTag items){
                int i=0;
                for(var entry:items){
                    String line=JSON.toJson(new Row(name,"raw."+field,i++,NbtOps.INSTANCE.convertTo(JsonOps.INSTANCE,entry)));
                    if(line.length()>8000000)throw new IOException("Record too large");
                    writer.write(line);
                    writer.newLine();count++;
                }
            }else rows("field."+field,List.of(NbtOps.INSTANCE.convertTo(JsonOps.INSTANCE,value)));
        }
    }
    static String run(ServerLevel level,Path root,String[] a)throws Exception{
        boolean archive=a.length>1&&a[1].equals("archive");
        if(archive)a=Arrays.copyOfRange(a,1,a.length);
        Path output=root.resolve(archive?"archive-v1.jsonl":"records-v1.jsonl");
        if(a.length>=2&&a[1].equals("find")){
            if(a.length<3)throw new IOException("find text [page]");
            int page=a.length>3?Integer.parseInt(a[3]):1;
            return new LegacyEditor(output).find(a[2],page);
        }
        if(a.length>=2&&Set.of("edit","restore","history","show").contains(a[1]))
            return new LegacyEditor(output).run(a);
        var session=NativeCanvas.session();
        var source=root.getParent().getParent().resolve("dimensions/minecraft/overworld/data/oceancanvas");
        Path tmp=Files.createTempFile(root,"index-",".tmp");
        try{
            LegacyRecords index;
            int stores=0;
            try(var out=Files.newBufferedWriter(tmp)){
                index=new LegacyRecords(out);
                index.digest.update(session.completedIdentity());
                if(archive){
                    stores=index.archive(source,"current/");
                    stores+=index.archive(root.getParent().getParent().resolve("data/oceancanvas"),"classic/");
                }else {
                var names=new TreeSet<>(legacySources());
                for(String name:names){
                    var path=source(root,source,name);
                    if(Files.notExists(path))continue;
                    if(!Files.isRegularFile(path,LinkOption.NOFOLLOW_LINKS)||Files.size(path)>64000000)throw new IOException("Invalid store");
                    index.name=name;
                    var raw=NbtIo.readCompressed(path,NbtAccounter.create(128000000)).getCompound("data").orElseThrow();
                    index.digest.update(RecoveryTransaction.hash(path).getBytes(UTF_8));
                    index.decode(level,raw);stores++;
                    if(name.equals("forever_world_data")&&OceanCanvasForeverWorldData.TYPE.codec().parse(NbtOps.INSTANCE,raw).getOrThrow().protectedBuilds().size()!=raw.getListOrEmpty("protectedBuilds").size())
                        throw new IOException("Malformed historical protection");
                }
                }
            }
            if(stores==0)throw new IOException("No legacy stores");
            index.locks.removeAll(session.protection.locks());
            index.digest.update(RecoveryTransaction.hash(tmp).getBytes(UTF_8));
            String token=HexFormat.of().formatHex(index.digest.digest(index.locks.stream().map(Object::toString).sorted().toList().toString().getBytes(UTF_8))).substring(0,32);
            if(a.length==1)return "Convert "+stores+" stores, "+index.count+" records, add "+index.locks.size()+" locks. Confirm "+token;
            if(a.length!=2||!a[1].equals(token))throw new IOException("Stale conversion");
            if(!index.locks.isEmpty())session.protection.update(NativeCanvas.geometry(),index.locks,session.protection.revision(),"protect","");
            RecoveryTransaction.sync(tmp);
            Files.move(tmp,output,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
            return "Converted "+stores+" stores into "+output.getFileName();
        }finally{Files.deleteIfExists(tmp);}
    }
    // Preserve field types in the original files. Never execute archived jobs or infer locks.
    private int archive(Path dir,String prefix)throws Exception{
        if(Files.notExists(dir))return 0;
        if(!Files.isDirectory(dir,LinkOption.NOFOLLOW_LINKS)||Files.isSymbolicLink(dir.getParent()))
            throw new IOException("Invalid archive directory");
        int total=0;
        try(var files=Files.list(dir)){
            for(Path path:files.filter(p->p.toString().endsWith(".dat")).limit(513).sorted().toList()){
                if(++total>512||!Files.isRegularFile(path,LinkOption.NOFOLLOW_LINKS)||Files.size(path)>64000000)
                    throw new IOException("Invalid archive store");
                name=prefix+path.getFileName();
                String hash=RecoveryTransaction.hash(path);
                var tag=NbtIo.readCompressed(path,NbtAccounter.create(128000000));
                if(!hash.equals(RecoveryTransaction.hash(path)))throw new IOException("Store changed");
                rows("source",List.of(hash));
                // Prefixed names deliberately bypass the typed decoder, even for newer schemas.
                fields(tag.getCompound("data").orElse(tag));
            }
        }
        return total;
    }
    // Prefer the active SavedData file. Classic sources remain available in records archive.
    static Path source(Path root,Path modern,String name)throws IOException{
        Path file=modern.resolve(name+".dat");
        if(!Files.notExists(file,LinkOption.NOFOLLOW_LINKS))return file;
        Path classic=root.getParent().getParent().resolve("data/oceancanvas");
        if(Files.isSymbolicLink(classic)||Files.isSymbolicLink(classic.getParent()))throw new IOException("Linked legacy data");
        return classic.resolve(name+".dat");
    }
    private static List<String> legacySources(){
        var names=new ArrayList<>(WorkspaceUpgrade.SOURCES);
        names.addAll(List.of("planning_data","project_data","terrain_state","operation_history",
            "harness_evidence","job_scope_state","job_state","pregen_queue","pregen_recovery_journal",
            "restore_job_state","player_zones","protected_regions"));
        return names;
    }
}
