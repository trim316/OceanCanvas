package net.oceancanvas.v2;

import java.nio.file.*;
import java.util.*;

import net.fabricmc.fabric.api.event.lifecycle.v1.*;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.*;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.LevelResource;
import net.oceancanvas.v2.nativegen.NativeOceanGeneration;
import net.oceancanvas.v2.operation.CanvasCreationCheckpoint;
import net.oceancanvas.v2.operation.SaveWindow;
import org.slf4j.LoggerFactory;

public final class NativeCanvas {
    private static final org.slf4j.Logger LOG = LoggerFactory.getLogger("OceanCanvas");
    public static final OceanSectionPlan PLAN = new OceanSectionPlan(-64,320,40,62);
    private static volatile NativeCanvas current;
    private final MinecraftServer server;
    private final CanvasGeometry area;
    final StudioCanvas secondary;
    final Map<String,StudioCanvas> dimensions;
    StudioCanvas dimension(ServerLevel level){
        return dimensions.get(level.dimension().identifier().toString());
    }
    private final CanvasCreationCheckpoint checkpoint;
    private final int side;
    final Expansion expansion;
    final Set<RegionJob.Region> vanilla;
    final RegionProtection protection;
    private final RegionJob.Region job;
    private volatile ChunkJob policy;
    void commitTransfer(String plan)throws java.io.IOException{
        Path file=directory.resolve(ChunkJob.MASK);
        String body=(Files.exists(file)?Files.readString(file).substring(37):"")+plan;
        String text=ChunkJob.stamp(body);
        for(String key:List.of(ChunkJob.MASK,ChunkJob.MASK+".id")){
            Path tmp=Files.createTempFile(directory,"transfer-", ".tmp");
            Files.writeString(tmp,key.equals(ChunkJob.MASK)?text:text.substring(0,36));
            Files.move(tmp,directory.resolve(key),StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);
        }
        policy=new ChunkJob(body);
    }
    private final int[] workflow;
    private int total() { return workflow!=null?workflow.length: job!=null?1024:expansion.work!=null?expansion.work.length:expansion.depth==0?side*side:(int)area.intersectingChunks()-expansion.excluded.cardinality(); }
    boolean restricted(int x,int z) {
        return expansion.excluded(x>>4,z>>4) || protection.lockedChunk(x>>4,z>>4) || policy.vanilla(x>>4,z>>4,vanilla);
    }
    private final Path directory;
    private volatile Throwable storageFailure;
    private long lastProgress;
    private int nextSpaceCheck;
    private final SaveWindow writes = new SaveWindow(8192);
    private long waitingSince;
    private boolean paused;
    final List<StructurePolicy.Rule> structures;
    final int rules=rules();
    private static int rules() {
        return (flag("vegetation",false)?1:0) | (flag("monuments",true)?0:2) | (flag("shipwrecks",true)?0:4);
    }
    private static boolean flag(String key,boolean fallback) {
        return switch(System.getProperty("oceancanvas."+key,Boolean.toString(fallback))) {
            case "true" -> true;
            case "false" -> false;
            default -> throw new IllegalArgumentException(key+" requires true or false");
        };
    }
    private final Admission admission=new Admission(System.getProperty("oceancanvas.profile","balanced"));
    private final Map<ChunkPos,Long> issued=new HashMap<>();
    private long tickStart, heldSince;
    public static void savedDataFailure(Throwable error) {
        var n=current;
        if(n!=null)n.storageFailure=error;
    }
    public static void ioFailure(MinecraftServer server, Throwable error) {
        var n=current;
        if (n!=null && n.server==server) n.storageFailure=error;
    }

    private static final TicketType LOAD = new TicketType(TicketType.NO_TIMEOUT, TicketType.FLAG_LOADING);
    // Distinct from LOAD so overlapping edge and generation tickets can retire independently.
    private static final TicketType BORDER = new TicketType(TicketType.NO_TIMEOUT, TicketType.FLAG_LOADING);
    private final Map<ChunkPos,Integer> borderRefs=new HashMap<>();

    private boolean onRim(ChunkPos pos) {
        if(expansion.work!=null){
            for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=1;dz++)
                if(area.coverage(pos.x()+dx,pos.z()+dz)==CanvasGeometry.Coverage.OUTSIDE ||
                    expansion.excluded(pos.x()+dx,pos.z()+dz))return true;
            return false;
        }
        return job==null && (pos.x()==-side/2 || pos.x()==side/2-1 || pos.z()==-side/2 || pos.z()==side/2-1);
    }

    private boolean borderReady(ChunkPos pos) {
        if(!onRim(pos))return true;
        var source=server.overworld().getChunkSource();
        for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=1;dz++) {
            var adjacent=source.getChunkNow(pos.x()+dx,pos.z()+dz);
            if(adjacent==null || !adjacent.isLightCorrect())return false;
        }
        return true;
    }

    private void holdBorder(ChunkPos pos,boolean acquire) {
        if(!onRim(pos))return;
        var source=server.overworld().getChunkSource();
        for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=1;dz++) {
            if(dx==0 && dz==0)continue;
            var neighbor=new ChunkPos(pos.x()+dx,pos.z()+dz);
            if(acquire) {
                if(borderRefs.merge(neighbor,1,Integer::sum)==1)
                    source.addTicketWithRadius(BORDER,neighbor,0);
            } else if(borderRefs.merge(neighbor,-1,Integer::sum)==0) {
                source.removeTicketWithRadius(BORDER,neighbor,0);
                borderRefs.remove(neighbor);
            }
        }
    }

    private final List<ChunkPos> pending = new ArrayList<>();
    private final Map<ChunkPos,LightCheck> lightChecks=new HashMap<>();
    private record LightCheck(int attempts,java.util.concurrent.CompletableFuture<?> barrier) {}
    private int requested, verified, checkedEdges, relightRequests;
    private long start;
    private String state = "READY";

    public static boolean enabled() { return System.getProperty("oceancanvas.newSize") != null; }
    public static CanvasGeometry geometry() { return current.area; }
    public interface Scheduler {
        int budget(int requested,int completed,long now);
        default void start(Path root,int width,int chunks,UUID jobId) throws java.io.IOException {}
        default void finish(Path root,int completed,int pending,int tickets,long duration) throws java.io.IOException {}
    }
    private final Scheduler scheduler;
    public static void register() { register(()->(requested,completed,now)->requested); }
    public static void register(java.util.function.Supplier<Scheduler> factory) {
        ServerLifecycleEvents.SERVER_STARTING.register(s -> {
            try { current = new NativeCanvas(s,factory.get()); }
            catch (Exception e) { throw new IllegalStateException("Native canvas admission refused", e); }
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(s -> current = null);
        ServerTickEvents.START_SERVER_TICK.register(s -> {
            if(current!=null && current.server==s) current.tickStart=System.nanoTime();
        });
        ServerTickEvents.END_SERVER_TICK.register(s -> {
            if(current==null)return;
            current.tick();
            int running=0;
            for(var canvas:current.dimensions.values())if(canvas.running())running++;
            for(var canvas:current.dimensions.values())canvas.tick(s,current.storageHealthy(),running);
        });
        CommandRegistrationCallback.EVENT.register((d,r,e) -> d.register(Commands.literal("oceancanvas")
            .then(StructureRepair.command())
            .then(Commands.literal("pause").requires(NativeCanvas.adminPermission()).executes(c -> current.pause(true)))
            .then(Commands.literal("resume").requires(NativeCanvas.adminPermission()).executes(c -> current.pause(false)))
            .then(Commands.literal("status").executes(c -> {
                c.getSource().sendSuccess(() -> Component.literal(current.status()), false);
                return 1;
            }))));
    }

    final StructureRepair repair=new StructureRepair();
    static NativeCanvas session() { return Objects.requireNonNull(current,"Server not ready"); }
    boolean storageHealthy() { return storageFailure==null; }
    byte[] completedIdentity() throws java.io.IOException {
        if(!state.equals("COMPLETE") || !storageHealthy())
            throw new java.io.IOException("Healthy completed canvas required");
        if(Files.getFileStore(directory).getUsableSpace()<2_000_000_000L)
            throw new java.io.IOException("Low disk space");
        var currentPolicy=ChunkJob.load(directory.resolve(ChunkJob.MASK));
        if(!currentPolicy.selected.equals(policy.selected)||!currentPolicy.natural.equals(policy.natural))
            throw new java.io.IOException("Chunk policy changed");
        if(!protection.intact() || !vanilla.equals(RegionJob.read(directory.resolve(RegionJob.VANILLA))))
            throw new java.io.IOException("Region records changed. Restart before editing.");
        return checkpoint.savedIdentity();
    }

    static boolean admin(net.minecraft.commands.CommandSourceStack source) {
        return adminPermission().test(source);
    }
    static java.util.function.Predicate<net.minecraft.commands.CommandSourceStack> adminPermission(){
        return net.fabricmc.fabric.api.permission.v1.PermissionPredicates.require(
            net.fabricmc.fabric.api.permission.v1.PermissionNode.of("oceancanvas","command/generation"),
            net.minecraft.server.permissions.PermissionLevel.ADMINS);
    }
    int pause(boolean value) {
        if (state.equals("FAILED") || state.equals("COMPLETE")) return 0;
        paused=value;
        LOG.info("OC {}",status());
        return 1;
    }
    private NativeCanvas(MinecraftServer s,Scheduler scheduler) throws Exception {
        this.scheduler=scheduler;
        server=s;
        int size=Integer.parseInt(System.getProperty("oceancanvas.newSize"));
        if (size<32 || size>20000 || size%2!=0) throw new IllegalArgumentException("Use even widths, 32..20000");
        side=2*((size+31)/32);
        var original=new CanvasGeometry(-size/2,-size/2,size/2,size/2);
        Path root=s.getWorldPath(LevelResource.ROOT), dir=root.resolve("oceancanvas-native");
        directory=dir;
        policy=ChunkJob.load(dir.resolve(ChunkJob.MASK));
        var tasks=ChunkJob.load(dir.resolve(ChunkJob.PENDING));
        workflow=tasks.selected.isEmpty()?null:tasks.selected.stream().toArray();
        vanilla=RegionJob.read(dir.resolve(RegionJob.VANILLA));
        protection=new RegionProtection(dir);
        Path pendingJob=dir.resolve(RegionJob.JOB);
        job=Files.notExists(pendingJob)?null:RegionJob.Region.parse(Files.readString(pendingJob));

        if(job!=null || !vanilla.isEmpty() || !protection.locks().isEmpty() || !protection.precise().empty()) {
            if(!Files.isRegularFile(dir.resolve("creation.saved")) ||
                (job!=null && (protection.locks().contains(job)||protection.precise().intersects(job))))
                throw new IllegalStateException("Unconfirmed or protected region operation");
        }
        var options=s.getWorldGenSettings().options();
        String originVersion="26.4.1";
        if(Files.isRegularFile(dir.resolve("creation.saved"))){
            try(var receipt=new java.io.DataInputStream(Files.newInputStream(dir.resolve("creation.saved")))){
                receipt.readInt();receipt.readLong();receipt.readLong();receipt.readUTF();receipt.readLong();
                originVersion=receipt.readUTF();
                if(!Set.of("26.2","26.4.1").contains(originVersion))throw new java.io.IOException("Unknown creation version");
            }
        }
        var spec=new CanvasCreationCheckpoint.Spec("minecraft:overworld",options.seed(),originVersion,original,PLAN,options.generateStructures(),rules);
        CanvasCreationCheckpoint initial;
        structures=StructurePolicy.open(dir);
        if (Files.exists(dir.resolve("creation.intent"))) {
            initial=CanvasCreationCheckpoint.resume(dir,spec);
            if (Files.exists(dir.resolve("creation.saved"))) {
                CanvasCreationCheckpoint.requireSaved(dir,spec);
                if(job==null)state="COMPLETE";
            }
        } else {
            for (String name : List.of("dimensions","data/minecraft/forced_chunks.dat","region","entities","poi","oceancanvas-core"))
                if (!Files.notExists(root.resolve(name))) throw new IllegalStateException("Existing world: "+name);
            if(Files.getFileStore(root).getUsableSpace()<2_000_000_000L+original.intersectingChunks()*6144L)
                throw new IllegalStateException("Insufficient space for region files and save reserve");
            initial=CanvasCreationCheckpoint.begin(dir,spec);
        }
        expansion=Expansion.open(dir,spec,initial,protection);
        area=expansion.area;
        secondary=new StudioCanvas(root,original,"studio");
        dimensions=CanvasPacks.load(root,secondary);
        checkpoint=expansion.receipt;
        for(var r:vanilla)if(!r.inside(area))throw new IllegalStateException("Invalid vanilla region");
        if(job!=null && (!job.inside(area)||expansion.work!=null))throw new IllegalStateException("Conflicting jobs");
        if(workflow!=null){
            if(job!=null||expansion.work!=null||!Files.exists(dir.resolve("creation.saved")))throw new IllegalStateException("Job conflict");
            for(int k:workflow){
                var p=Expansion.pos(k);
                if(!policy.selected.get(k)||policy.natural.get(k)!=tasks.natural.get(k)||expansion.excluded(p.x(),p.z())||
                    area.coverage(p.x(),p.z())!=CanvasGeometry.Coverage.FULL||protection.lockedChunk(p.x(),p.z()))
                    throw new IllegalStateException("Unsafe workflow");
            }
        }
        if(workflow!=null||expansion.work!=null)state="READY";
        if(state.equals("COMPLETE"))verified=total();
        if(expansion.depth>0)LOG.info("OC expanded bounds {} depth={} retained={}",Expansion.bounds(area),expansion.depth,expansion.excluded.cardinality());
        LOG.info("OC native {}", status());
    }

    private Path diagnosticRoot(){
        return expansion.depth==0?directory:directory.resolve("expansion-"+expansion.depth);
    }
    private int rate(){
        var archive=diagnosticRoot().resolve("native-diagnostics-"+checkpoint.operationId()+".zip");
        try(var zip=new java.util.zip.ZipFile(archive.toFile())){
            Properties p=new Properties();
            try(var stream=zip.getInputStream(zip.getEntry("generation.properties"))){
                p.load(new java.io.ByteArrayInputStream(stream.readNBytes(8192)));
            }
            return Math.clamp(Long.parseLong(p.getProperty("verifiedFullAndLit"))*1000/Long.parseLong(p.getProperty("elapsedMillis")),1,10000);
        }catch(Exception unavailable){return 0;}
    }
    String forecast(String delta,boolean queue)throws java.io.IOException{
        completedIdentity();
        var next=Expansion.grow(area,delta);
        Path request=directory.resolve("expand-"+(expansion.depth+1)+".txt");
        if(!Files.notExists(request))throw new java.io.IOException("Already queued");
        var scan=Expansion.scan(directory,area,next,protection);
        int count=scan.fresh().cardinality();
        long space=Files.getFileStore(directory).getUsableSpace();
        if(queue){
            if(count==0||space<2_000_000_000L+8192L*count)throw new IllegalArgumentException();
            Expansion.publish(request,(checkpoint.operationId()+"\n"+delta.trim()).getBytes(java.nio.charset.StandardCharsets.UTF_8));
        }
        return count+" "+scan.existing()+" "+scan.locked()+" "+area.intersectingChunks()+" "+space+" "+rate();
    }
    public static boolean studio(ServerLevel level) {
        return current!=null&&level.dimension()!=Level.OVERWORLD&&current.dimension(level)!=null;
    }
    public static CanvasGeometry geometry(ServerLevel level){
        return studio(level)?current.dimension(level).area:current.area;
    }
    private boolean inside(ServerLevel level, ChunkPos p) {
        if(studio(level))return level.getServer()==server && level.getMinY()==PLAN.minY()
            && level.getMaxY()+1==PLAN.maxYExclusive()
            && !dimension(level).excluded(p.x(),p.z()) && dimension(level).area.coverage(p.x(),p.z())!=CanvasGeometry.Coverage.OUTSIDE;
        return level.getServer()==server && level.dimension()==Level.OVERWORLD &&
            !expansion.excluded(p.x(),p.z()) && area.coverage(p.x(),p.z())!=CanvasGeometry.Coverage.OUTSIDE &&
            !policy.vanilla(p.x(),p.z(),vanilla);
    }
    public static boolean inCanvas(ServerLevel level, ChunkPos p) {
        var n=current;
        return n!=null && n.inside(level,p);
    }
    public static boolean usesNativeTerrain(ServerLevel level, ChunkPos p) {
        var n=current;
        if(n!=null&&studio(level)&&!n.dimension(level).exclusions.isEmpty()){
            for(int dx=-4;dx<=4;dx++)for(int dz=-4;dz<=4;dz++)
                if(n.dimension(level).excluded(p.x()+dx,p.z()+dz))return false;
        }
        if(n!=null && !studio(level) && n.expansion.depth>0){
            for(int dx=-4;dx<=4;dx++)for(int dz=-4;dz<=4;dz++)
                if(n.expansion.excluded(p.x()+dx,p.z()+dz))return false;
        }
        return n!=null && n.inside(level,p) && geometry(level).contains(p.getMinBlockX()-64,p.getMinBlockZ()-64)
            && geometry(level).contains(p.getMinBlockX()+79,p.getMinBlockZ()+79);
    }
    public static void beforeLight(ServerLevel level, ChunkAccess chunk) {
        var n=current;
        if(n==null || !n.inside(level,chunk.getPos()) || !(chunk instanceof ProtoChunk proto)
            || chunk.getPersistedStatus()!=ChunkStatus.INITIALIZE_LIGHT) return;
        if(chunk.getMinY()!=PLAN.minY() || chunk.getMaxY()+1!=PLAN.maxYExclusive() || chunk.isUpgrading())
            throw new IllegalStateException("Unsupported world geometry");
        boolean partial=geometry(level).coverage(chunk.getPos().x(),chunk.getPos().z())==CanvasGeometry.Coverage.PARTIAL;
        if(!usesNativeTerrain(level,chunk.getPos())) {
            boolean[] emptyBefore=new boolean[proto.getSections().length];
            for(int i=0;i<emptyBefore.length;i++) emptyBefore[i]=proto.getSection(i).hasOnlyAir();
            if(partial) PartialEdge.apply(level,proto,geometry(level),PLAN);
            else {
                for (var pos : Set.copyOf(proto.getBlockEntitiesPos())) proto.removeBlockEntity(pos);

                proto.getEntities().clear();
                Arrays.fill(proto.getPostProcessing(),null);
                // LIGHT has vanilla radius-one dependencies on INITIALIZE_LIGHT.
                // All adjacent decorators have now finished. Keep the vanilla pyramid intact.

                NativeOceanGeneration.replaceSections(proto,PLAN);
            }
            proto.initializeLightSources();
            var lighting=level.getChunkSource().getLightEngine();
            for(int i=0;i<emptyBefore.length;i++) {
                boolean empty=proto.getSection(i).hasOnlyAir();
                if(empty!=emptyBefore[i])
                    lighting.updateSectionStatus(net.minecraft.core.SectionPos.of(proto.getPos(),proto.getSectionYFromSectionIndex(i)),empty);
            }
            Heightmap.primeHeightmaps(proto,EnumSet.allOf(Heightmap.Types.class));
        }
        if(!partial && !OceanStructures.interior(level,chunk.getPos())) fillOcean(level,chunk);
        chunk.markUnsaved();
    }
    public static void fillOcean(ServerLevel level,ChunkAccess chunk) {
        var ocean=level.registryAccess().lookupOrThrow(Registries.BIOME).getOrThrow(Biomes.OCEAN);
        chunk.fillBiomes((x,y,z)->ocean);
        chunk.markUnsaved();
    }

    String status() { return (paused ? "PAUSED" : state)+" "+verified+"/"+total()+" queued="+pending.size()+" rules="+rules+" "+admission; }
    private void tick() {
        if(state.equals("COMPLETE") || state.equals("FAILED")) return;
        try {
            if(start==0) { start=lastProgress=System.nanoTime(); state="RUNNING";
                if(job==null&&workflow==null) scheduler.start(directory,area.maxXExclusive()-area.minX(),total(),checkpoint.operationId());
            }
            if(storageFailure!=null) throw new IllegalStateException("Chunk storage failure",storageFailure);
            if(verified>=nextSpaceCheck) {
                if(Files.getFileStore(directory).getUsableSpace()<2_000_000_000L)
                    throw new IllegalStateException("Storage reserve reached");
                nextSpaceCheck=verified+4096;
            }
            if(!pending.isEmpty() && System.nanoTime()-lastProgress>120_000_000_000L)
                throw new IllegalStateException("Chunk queue stalled at "+pending.getFirst());
            var source=server.overworld().getChunkSource();
            for(var it=pending.iterator();it.hasNext();) {
                var pos=it.next();
                var chunk=source.getChunkNow(pos.x(),pos.z());
                if(chunk==null || !borderReady(pos)) continue;
                if(!edgeLightingReady(chunk)) continue;
                verify(chunk);
                lastProgress=System.nanoTime();
                source.removeTicketWithRadius(LOAD,pos,0);
                holdBorder(pos,false);
                issued.remove(pos);
                it.remove();
                if(++verified%1024==0) LOG.info("OC progress {} elapsedMs={}",status(),millis());
            }
            if (!writes.admit(verified, verified==total(), () -> source.chunkMap.synchronize(false))) {
                scheduler.budget(0,verified,System.nanoTime());
                if (waitingSince==0) {
                    waitingSince=System.nanoTime();
                    LOG.info("OC waiting for chunk writes {}",status());
                }
                if (System.nanoTime()-waitingSince>300_000_000_000L)
                    throw new IllegalStateException("Chunk storage stalled");
                return;
            }
            if (waitingSince!=0) {
                LOG.info("OC writes caught up in {} ms", (System.nanoTime()-waitingSince)/1000000);
                waitingSince=0;
            }
            if(verified==total()) {
                if(!server.saveEverything(true,true,true)) throw new IllegalStateException("Save refused");
                if(storageFailure!=null) throw new IllegalStateException("Final save failed",storageFailure);
                if(!lightChecks.isEmpty() || !issued.isEmpty() || !borderRefs.isEmpty()) throw new IllegalStateException("Lighting still pending");
                LOG.info("OC edge light verification checked={} rechecks={} outstanding={}",checkedEdges,relightRequests,lightChecks.size());
                checkpoint.acknowledgeSave();
                if(job!=null) Files.delete(directory.resolve(RegionJob.JOB));
                else if(workflow!=null){
                    var path=directory.resolve(ChunkJob.PENDING);
                    var tasks=ChunkJob.load(path);
                    String report="stages=regenerate,pregen,heightmaps,lighting,save\nverifiedFullAndLit="+verified+
                        "\nvanilla="+tasks.natural.cardinality()+"\nelapsedMillis="+millis()+"\n"+Files.readString(path);
                    Expansion.publish(directory.resolve("workflow-"+UUID.randomUUID()+".txt"),report.getBytes(java.nio.charset.StandardCharsets.UTF_8));
                    Files.delete(directory.resolve(ChunkJob.PENDING));
                }
                else scheduler.finish(diagnosticRoot(),verified,pending.size(),issued.size(),millis());
                state="COMPLETE";
                LOG.info("OC finished {} elapsedMs={}",status(),millis());
                return;
            }
            if(paused) { scheduler.budget(0,verified,System.nanoTime()); heldSince=0; return; }
            if(pending.isEmpty()) lastProgress=System.nanoTime();
            long now=System.nanoTime();
            Runtime runtime=Runtime.getRuntime();
            double heap=(runtime.totalMemory()-runtime.freeMemory())/(double)runtime.maxMemory();
            int count=admission.next((now-tickStart)/1e6,heap,now,issued.values());
            count=Math.min(count,scheduler.budget(count,verified,now));
            if(count==0 && pending.isEmpty()) {
                if(heldSince==0) heldSince=now;
                if(now-heldSince>120_000_000_000L) throw new IllegalStateException("Persistent resource pressure: "+admission);
            } else heldSince=0;
            while(requested<total() && count-->0) {
                var pos=position(requested);
                source.addTicketWithRadius(LOAD,pos,0);
                pending.add(pos);
                holdBorder(pos,true);
                issued.put(pos,now);
                requested++;
            }
        } catch(Exception e) {
            for(var pos:pending) server.overworld().getChunkSource().removeTicketWithRadius(LOAD,pos,0);
            for(var neighbor:borderRefs.keySet())
                server.overworld().getChunkSource().removeTicketWithRadius(BORDER,neighbor,0);
            borderRefs.clear();
            state="FAILED";
            LOG.error("OC halted "+status(),e);
        }
    }
    // Visit compact 16-row strips. The final strip may be shorter.
    private ChunkPos position(int i) {
        if(expansion.work!=null)return Expansion.pos(expansion.work[i]);
        if(workflow!=null)return Expansion.pos(workflow[i]);
        if(job!=null) return new ChunkPos(job.x()*32+i%32,job.z()*32+i/32);
        int startRow=(i/side/16)*16;
        int rows=Math.min(16,side-startRow);
        int index=i-startRow*side;
        int x=index/rows;
        if((startRow/16%2)!=0) x=side-1-x;
        return new ChunkPos(x-side/2,startRow+index%rows-side/2);
    }
    private long millis() { return (System.nanoTime()-start)/1000000; }
    /** The edge was decorated as vanilla. Its neighbors can have initialized light
     * before the masked write. Keep our ticket through the terrain and lighting
     * phases and let Minecraft recompute suspect cells before retirement. */
    private boolean edgeLightingReady(LevelChunk chunk) {
        var pos=chunk.getPos();
        if(workflow!=null || job!=null || usesNativeTerrain(server.overworld(),pos)) return true;
        var prior=lightChecks.get(pos);
        if(prior!=null) {
            if(!prior.barrier().isDone()) return false;
            prior.barrier().join();
            lightChecks.remove(pos);
        }
        var engine=server.overworld().getChunkSource().getLightEngine();
        var sky=engine.getLayerListener(LightLayer.SKY);
        var cursor=new BlockPos.MutableBlockPos();
        int updates=0;
        for(int x=pos.getMinBlockX();x<=pos.getMaxBlockX();x++)
            for(int z=pos.getMinBlockZ();z<=pos.getMaxBlockZ();z++) {
                if(!area.contains(x,z)) continue;
                for(int y=PLAN.seaY()+1;y>PLAN.floorY();y--) {
                    int direct=Math.max(0,15-(PLAN.seaY()+1-y));
                    int observed=sky.getLightValue(cursor.set(x,y,z));
                    if(observed==direct)continue;
                    // After a settlement pass, every extra level must have an
                    // adjacent brighter predecessor, as in the saved-world audit.
                    if(prior!=null && observed>direct) {
                        boolean supported=false;
                        for(var d:net.minecraft.core.Direction.values())
                            if(sky.getLightValue(cursor.relative(d))>observed){supported=true;break;}
                        if(supported)continue;
                    }
                    if(prior!=null && prior.attempts()>=5)
                        throw new IllegalStateException("Unsettled water "+cursor+" sky="+observed+" minimum="+direct);
                    // A neighboring cave may still carry light propagated from
                    // the pre-canvas terrain. Recheck the supplying face too.
                    for(var direction:net.minecraft.core.Direction.Plane.HORIZONTAL) {
                        var neighbor=cursor.relative(direction);
                        if(!area.contains(neighbor.getX(),neighbor.getZ())) engine.checkBlock(neighbor);
                    }
                    engine.checkBlock(cursor.immutable());
                    updates++;
                }
            }
        if(updates==0) {
            checkedEdges++;
            if(prior!=null) chunk.markUnsaved();
            return true;
        }
        relightRequests+=updates;
        lightChecks.put(pos,new LightCheck(prior==null?1:prior.attempts()+1,engine.waitForPendingTasks(pos.x(),pos.z())));
        return false;
    }

    private void verify(ChunkAccess c) {
        if(!c.isLightCorrect() || c.getPersistedStatus()!=ChunkStatus.FULL)
            throw new IllegalStateException("Incomplete "+c.getPos());
        if(policy.vanilla(c.getPos().x(),c.getPos().z(),vanilla)) {
            var check=new BlockPos.MutableBlockPos();
            for(var type:ChunkStatus.FINAL_HEIGHTMAPS){
                if(!c.hasPrimedHeightmap(type))throw new IllegalStateException("Missing "+type);
                if(workflow!=null)for(int x=0;x<16;x++)for(int z=0;z<16;z++){
                    int y=c.getMinY()+16*c.getHighestFilledSectionIndex()+15;
                    while(y>=c.getMinY()&&!type.isOpaque().test(c.getBlockState(check.set(x,y,z))))y--;
                    if(c.getHeight(type,x,z)!=y)throw new IllegalStateException("Vanilla height mismatch "+c.getPos());
                }
            }
            return;
        }
        boolean structure=usesNativeTerrain(server.overworld(),c.getPos()) &&
            c.getAllReferences().keySet().stream().anyMatch(s->OceanStructures.ocean(s,server.overworld()));
        var cursor=new BlockPos.MutableBlockPos();
        for(int x=0;x<16;x++) for(int z=0;z<16;z++) {
            if(!area.contains(c.getPos().getMinBlockX()+x,c.getPos().getMinBlockZ()+z)) continue;
            for(var t:ChunkStatus.FINAL_HEIGHTMAPS) {
                int h=c.getHeight(t,x,z);
                int expected=t==Heightmap.Types.OCEAN_FLOOR?40:62;
                if(structure) {
                    expected=c.getMinY()+16*c.getHighestFilledSectionIndex()+15;
                    while(expected>=c.getMinY() && !t.isOpaque().test(c.getBlockState(cursor.set(x,expected,z)))) expected--;
                }
                if(h!=expected)
                    throw new IllegalStateException("Height "+c.getPos()+" "+t+" "+x+","+z+"="+h+" state="+c.getBlockState(new BlockPos(x,h,z)));
            }
        }
        if(area.coverage(c.getPos().x(),c.getPos().z())==CanvasGeometry.Coverage.PARTIAL) return;
        var pos=c.getPos().getMiddleBlockPosition(62);
        if((!structure && (!c.getBlockState(pos).is(Blocks.WATER) || !c.getBlockState(pos.above()).isAir()))
            || !c.getBiome(pos.getX(),60,pos.getZ()).is(Biomes.OCEAN))
            throw new IllegalStateException("Surface or biome "+pos);
    }
}
