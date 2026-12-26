package net.oceancanvas.v2;

import java.nio.file.*;
import java.util.*;
import net.fabricmc.fabric.api.event.lifecycle.v1.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.oceancanvas.mod.project.OceanCanvasProjectData.RegionStage;
import net.oceancanvas.mod.project.OceanCanvasPlanningData;
import static net.oceancanvas.v2.Projects.*;

/** One bounded preview per server. Only explicit confirmation writes a project frame. */
final class SavedAtlas {
    private static SavedAtlas current;
    private final ServerLevel level;
    private final CanvasGeometry area;
    private final StoredHealth reads;
    private final String scope;
    private final boolean atlas;
    private final Path path;
    private final Book base;
    private final ArrayList<Item> items;
    private final Set<String> known=new HashSet<>();
    private final String token=UUID.randomUUID().toString();
    private int visited,missing,invalid;
    private long expires;
    private String failure;

    static void register(){
        ServerLifecycleEvents.SERVER_STOPPED.register(s->current=null);
        ServerTickEvents.END_SERVER_TICK.register(s->{
            if(current!=null){
                if(current.expires!=0 && System.nanoTime()-current.expires>=0)current=null;
                else if(current.expires==0)current.tick();
            }
        });
    }

    static String command(MinecraftServer server,Path root,String[] args,StudioCanvas canvas)throws Exception{
        var level=canvas==null?server.overworld():canvas.level(server);
        var area=canvas==null?NativeCanvas.geometry():canvas.area;
        boolean atlas=args[0].equals("atlas");
        if(args.length==5){
            if(current!=null && current.expires==0)return "Saved search running. Check status or cancel.";
            int x=Integer.parseInt(args[2]),z=Integer.parseInt(args[3]),r=Integer.parseInt(args[4]);
            if(x< -625||x>624||z< -625||z>624||r<0||r>32)return "Chunk range -625..624 and radius 0..32";
            var window=new CanvasGeometry(Math.max((x-r)*16,area.minX()),Math.max((z-r)*16,area.minZ()),
                Math.min((x+r+1)*16,area.maxXExclusive()),Math.min((z+r+1)*16,area.maxZExclusive()));
            current=new SavedAtlas(level,area,window,atlas,root,canvas);
            return "Saved search queued "+current.reads.total+" chunks";
        }
        var job=current;
        if(job==null || job.level!=level || job.atlas!=atlas)return "No matching saved search";
        if(args.length==3 && args[2].equals("cancel")){
            current=null;return "Saved search cancelled";
        }
        if(!area.equals(job.area))return "Canvas changed. Start a new search.";
        if(args.length==3 && args[2].equals("status"))return job.status();
        if(args.length==4 && args[2].equals("confirm")){
            if(job.expires==0 || job.failure!=null || !args[3].equals(job.token) ||
                System.nanoTime()-job.expires>=0 || job.added()==0)return "Invalid saved preview";
            var s=NativeCanvas.session();
            String grid=canvas==null?s.protection.grid(area,s.vanilla):canvas.protection.grid(area,Set.of());
            String zones=(canvas==null?s.protection:canvas.protection).zones(area);
            var book=Files.exists(job.path)?Projects.load(job.path):null;
            if(!Objects.equals(book,job.base))return "Project changed. Start a new search.";
            var history=new ArrayList<Frame>();
            if(book!=null)history.addAll(book.history());
            else history.add(new Frame("Start",0,List.of(),0,grid,zones,job.scope));
            Projects.validate(job.items);
            history.addFirst(new Frame("Saved features",System.currentTimeMillis(),List.copyOf(job.items),
                history.getFirst().active(),grid,zones,job.scope));
            if(history.size()>32)history.removeLast();
            Projects.store(job.path,new Book(1,book==null?1:book.sequence()+1,
                Math.addExact(book==null?1:book.next(),job.added()),history));
            current=null;
            return "Saved bookmarks "+job.added();
        }
        return "Use saved chunkX chunkZ radius, saved status, saved cancel or saved confirm token";
    }

    private SavedAtlas(ServerLevel level,CanvasGeometry area,CanvasGeometry window,boolean atlas,Path root,StudioCanvas canvas)throws Exception{
        this.level=level;this.area=area;this.atlas=atlas;
        scope=canvas==null?null:canvas.id;
        reads=new StoredHealth(window);
        path=root.getParent().resolve("projects-v1.json");
        base=Files.exists(path)?Projects.load(path):null;
        items=new ArrayList<>();
        if(base!=null)items.addAll(base.history().getFirst().items());
        for(var item:items)if(Objects.equals(scope,item.dimension()))known.add(item.note());
    }

    private int added(){return items.size()-(base==null?0:base.history().getFirst().items().size());}
    private String status(){
        String summary=" examined="+visited+"/"+reads.total+" missing="+missing+" invalid="+invalid;
        if(failure!=null)return failure+summary;
        if(expires==0)return "Searching"+summary;
        return "Saved preview "+added()+summary+(added()==0?"":" confirm "+token);
    }

    private void tick(){
        try{
            reads.fill(level);
            long start=System.nanoTime();
            while(System.nanoTime()-start<4_000_000L){
                var read=reads.poll();
                if(read==null)break;
                visited++;
                var tag=read.future().join().orElse(null);
                if(tag==null){missing++;continue;}
                if(!"Restricted".equals(reads.inspect(tag,read.x(),read.z(),false))){invalid++;continue;}
                inspect(tag,read.x(),read.z());
            }
            if(visited<reads.total)return;
            Projects.validate(items);
        }catch(RuntimeException error){
            org.slf4j.LoggerFactory.getLogger("OceanCanvas").warn("Saved search stopped at record {}",visited,error);
            failure=items.size()>128?"Project limit exceeded. Reduce search radius.":"Read or validation failed. Check saved chunks and project limits.";
        }
        expires=System.nanoTime()+300_000_000_000L;
        org.slf4j.LoggerFactory.getLogger("OceanCanvas").info("OC saved search examined={} added={} missing={} invalid={} failed={}",
            visited,added(),missing,invalid,failure!=null);
    }

    private void add(String title,String note,int x,int y,int z){
        if(!area.contains(x,z)||y< -64||y>319||!known.add(note))return;
        int id=Math.addExact(base==null?1:base.next(),added());
        items.add(new Item(id,Kind.BOOKMARK,WorkspaceUpgrade.fit(title,48),note,x,y,z,0,0,
            RegionStage.COMPLETE,List.of(),null,scope));
        if(items.size()>128)throw new IllegalArgumentException("Project limit");
    }

    private void inspect(CompoundTag tag,int x,int z){
        var starts=tag.getCompoundOrEmpty("structures").getCompoundOrEmpty("starts");
        for(String key:new TreeSet<>(starts.keySet())){
            var structure=starts.getCompoundOrEmpty(key);
            var pieces=structure.getListOrEmpty("Children");
            if(pieces.isEmpty())continue;
            int[] box=null;
            for(int p=0;p<pieces.size();p++){
                var piece=pieces.getCompoundOrEmpty(p).getIntArray("BB").orElseThrow();
                if(piece.length!=6)throw new IllegalArgumentException("Piece bounds");
                if(box==null)box=piece.clone();
                for(int i=0;i<3;i++){
                    if(piece[i]>piece[i+3])throw new IllegalArgumentException("Piece order");
                    box[i]=Math.min(box[i],piece[i]);
                    box[i+3]=Math.max(box[i+3],piece[i+3]);
                }
            }
            add(key,"Natural "+key+" chunk "+x+" "+z,center(box,0),center(box,1),center(box,2));
        }
        if(!atlas)return;
        var maps=tag.getCompoundOrEmpty("Heightmaps");
        var floor=maps.getLongArray("OCEAN_FLOOR").orElseThrow();
        var surface=maps.getLongArray("WORLD_SURFACE").orElseThrow();
        for(var plan:OceanCanvasPlanningData.get(level).objects()){
            if(!plan.implemented()||plan.points().isEmpty())continue;
            var pt=plan.points().getFirst();
            if((pt.x()>>4)==x && (pt.z()>>4)==z)
                add(plan.name(),"Implemented plan "+plan.id(),pt.x(),height(surface,(pt.z()&15)*16+(pt.x()&15)),pt.z());
        }
        int min=320,max=-65,deep=0,peak=0;
        for(int i=0;i<256;i++){
            int y=height(floor,i)-1;
            if(y<min){min=y;deep=i;}
            if(y>max){max=y;peak=i;}
        }
        var sections=tag.getListOrEmpty("sections");
        for(int i:new int[]{136,deep,peak}){
            int y=height(floor,i);
            for(int n=0;n<sections.size();n++){
                var section=sections.getCompoundOrEmpty(n);
                if(section.getIntOr("Y",-100)!=(y>>4))continue;
                var biome=StoredHealth.Palette.read(section,"biomes",1).at(i,y);
                add(biome,"Biome "+biome,x*16+(i&15),y,z*16+(i>>4));
                break;
            }
        }
        String kind=min<62&&max>=62?"Shoreline":max-min>=20?"Steep relief":min<=20?"Deep basin":max>=100?"High ground":"";
        if(!kind.isEmpty()){
            int i=kind.equals("Deep basin")?deep:peak;
            add(kind,kind+" sampled region "+(x>>5)+" "+(z>>5),x*16+(i&15),height(floor,i),z*16+(i>>4));
        }
    }

    private static int center(int[] box,int i){return (int)(((long)box[i]+box[i+3]+1)>>1);}
    private static int height(long[] map,int i){
        int y=StoredHealth.packed(map,9,i)-64;
        if(y>320)throw new IllegalArgumentException("Height");
        return Math.min(y,319);
    }
}
