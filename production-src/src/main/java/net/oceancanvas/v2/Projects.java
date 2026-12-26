package net.oceancanvas.v2;

import com.google.gson.Gson;

import java.util.*;
import net.fabricmc.fabric.api.networking.v1.*;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

import java.nio.file.*;
import net.minecraft.world.level.storage.LevelResource;
import net.oceancanvas.mod.project.OceanCanvasProjectData.RegionStage;
import net.oceancanvas.mod.project.OceanCanvasPlanningData;

public final class Projects {
    static boolean validScope(String key){
        return key==null||key.matches("oceancanvas:(studio|canvas_[a-z][a-z0-9_]{0,31})");
    }
    public enum Kind { PROJECT, TASK, JOURNAL, BOOKMARK }
    public record Check(String id,String text,boolean complete){}
    public record TaskInfo(int parentTask,int priority,double weight,String phase,String plan,String region,List<Check> checks){
        public TaskInfo{
            checks=List.copyOf(checks);
            require(parentTask>=0&&Double.isFinite(weight)&&checks.size()<=128);
            require(phase!=null&&plan!=null&&region!=null);
            for(var row:checks)require(row.id()!=null&&row.text()!=null);
        }
        TaskInfo parent(int id){return new TaskInfo(id,priority,weight,phase,plan,region,checks);}
    }
    public record Item(int id,Kind kind,String title,String note,int x,int y,int z,int parent,int needs,RegionStage stage,List<Integer> extraNeeds,TaskInfo info,String dimension){
        public Item(int id,Kind kind,String title,String note,int x,int y,int z,int parent,int needs,RegionStage stage,List<Integer> extraNeeds,TaskInfo info){this(id,kind,title,note,x,y,z,parent,needs,stage,extraNeeds,info,null);}
        public String worldKey(){return dimension==null?"minecraft:overworld":dimension;}

        public Item(int id,Kind kind,String title,String note,int x,int y,int z,int parent,int needs,RegionStage stage,List<Integer> extraNeeds){
            this(id,kind,title,note,x,y,z,parent,needs,stage,extraNeeds,null);
        }
        public int parentTask(){return info==null?0:info.parentTask;}
        public Item details(TaskInfo value){return new Item(id,kind,title,note,x,y,z,parent,needs,stage,extraNeeds,value,dimension);}

        public Item{
            extraNeeds=extraNeeds==null?List.of():List.copyOf(extraNeeds);
            require(extraNeeds.isEmpty()||needs>0);
            require(!extraNeeds.contains(0)&&!extraNeeds.contains(needs)&&new HashSet<>(extraNeeds).size()==extraNeeds.size());
        }
        public Item(int id,Kind kind,String title,String note,int x,int y,int z,int parent,int needs,RegionStage stage){
            this(id,kind,title,note,x,y,z,parent,needs,stage,List.of());
        }
        public List<Integer> requirements(){
            var refs=new ArrayList<Integer>();
            if(needs!=0)refs.add(needs);
            refs.addAll(extraNeeds);
            return refs;
        }
    }
    public record Frame(String event,long time,List<Item> items,int active,String grid,String zones,String dimension){
        public Frame(String event,long time,List<Item> items,int active,String grid,String zones){this(event,time,items,active,grid,zones,null);}
        public String worldKey(){return dimension==null?"minecraft:overworld":dimension;}
}
    public record Book(int schema,int sequence,int next,List<Frame> history){}
    public record View(int sequence,int next,int index,int count,Frame frame,Frame current,String bounds,String forecast,PlanChannel.Sheet sheet,String world){}
    public static final Gson JSON=new Gson();
    public record Request(String action,String revision,String body) implements CustomPacketPayload {
        public static final Type<Request> TYPE=new Type<>(Identifier.fromNamespaceAndPath("oceancanvas","project_request_16"));
        public Type<Request> type(){return TYPE;}
    }
    public record Snapshot(boolean edit,String message,String body) implements CustomPacketPayload {
        public static final Type<Snapshot> TYPE=new Type<>(Identifier.fromNamespaceAndPath("oceancanvas","project_state_16"));
        public Type<Snapshot> type(){return TYPE;}

    }
    private record Upload(String revision,StringBuilder text,long deadline){}
    private record ExpansionPreview(String world,String delta,String token,long expires){}
    private static final Map<Object,ExpansionPreview> previews=new WeakHashMap<>();
    private static final Map<Object,Upload> uploads=new WeakHashMap<>();
    static String append(Object connection,Request request){
        long now=System.nanoTime();
        var upload=request.action.equals("begin")?new Upload(request.revision,new StringBuilder(),now+60_000_000_000L):uploads.remove(connection);
        require(upload!=null && upload.deadline>now && upload.revision.equals(request.revision));
        require(!request.body.isEmpty() && upload.text.length()+request.body.length()<=150000);
        upload.text.append(request.body);
        if(request.action.equals("finish"))return upload.text.toString();
        uploads.put(connection,upload);
        return null;
    }
    public static void register(){
        PayloadTypeRegistry.serverboundPlay().register(Request.TYPE,StreamCodec.<RegistryFriendlyByteBuf,Request>of(
            (b,r)->{b.writeUtf(r.action,12);b.writeUtf(r.revision,36);b.writeUtf(r.body,30000);},
            b->new Request(b.readUtf(12),b.readUtf(36),b.readUtf(30000))));
        PayloadTypeRegistry.clientboundPlay().register(Snapshot.TYPE,StreamCodec.<RegistryFriendlyByteBuf,Snapshot>of(
            (b,r)->{b.writeBoolean(r.edit);b.writeUtf(r.message,150);b.writeUtf(r.body,250000);},
            b->new Snapshot(b.readBoolean(),b.readUtf(150),b.readUtf(250000))));
        if(!NativeCanvas.enabled())return;
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(server->{
            if(server.getTickCount()%6000!=0)return;
            var path=server.getWorldPath(LevelResource.ROOT).resolve("oceancanvas-native/projects-v1.json");
            if(!Files.isRegularFile(path))return;
            try{
                if(!WorldHealth.get().writable(server.createCommandSourceStack()))return;
                var s=NativeCanvas.session();
                var area=NativeCanvas.geometry();
                var book=load(path);
                int priorSequence=book.sequence;
                var head=book.history.stream().filter(f->f.dimension==null).findFirst().orElse(null);
                String grid=s.protection.grid(area,s.vanilla),zones=s.protection.zones(area);
                if(head==null||!head.grid.equals(grid)||!head.zones.equals(zones))
                    book=change(book,new Request("snapshot","","Region change"),"Server",grid,zones);
                // Check only canvases with a map baseline in the retained timeline.
                // Creating a frame per idle pack could evict the entire undo history.
                var seen=new HashSet<String>();
                for(var frame:book.history){
                    if(frame.dimension==null||!seen.add(frame.dimension))continue;
                    var canvas=s.dimensions.get(frame.dimension);
                    if(canvas==null)continue;
                    String cells=canvas.protection.grid(canvas.area,Set.of());
                    String labels=canvas.protection.zones(canvas.area);
                    if(!cells.equals(frame.grid)||!labels.equals(frame.zones))
                        book=change(book,new Request("snapshot","","Region change"),"Server",cells,labels,canvas.id);
                }
                if(book.sequence!=priorSequence)store(path,book);
            }catch(Exception ex){
                System.getLogger("OceanCanvas").log(System.Logger.Level.WARNING,"Project map checkpoint skipped",ex);
            }
        });
        ServerPlayNetworking.registerGlobalReceiver(Request.TYPE,(q,c)->c.server().execute(()->{
            var player=c.player();
            if(player.hasDisconnected() || !ServerPlayNetworking.canSend(player,Snapshot.TYPE))return;
            var src=player.createCommandSourceStack();
            Request operation=q;
            if(Set.of("begin","part","finish").contains(q.action)){
                if(!NativeCanvas.admin(src))return;
                try{
                    var body=append(player,q);
                    if(body==null)return;
                    operation=new Request("import",q.revision,body);
                }catch(IllegalArgumentException ex){
                    ServerPlayNetworking.send(player,new Snapshot(false,"Transfer expired. Reload.",""));
                    return;
                }
            }
            try{
                var file=c.server().getWorldPath(LevelResource.ROOT).resolve("oceancanvas-native/projects-v1.json");
                var s=NativeCanvas.session();
                var area=NativeCanvas.geometry();
                String grid=s.protection.grid(area,s.vanilla),zones=s.protection.zones(area);
                var canvas=s.dimensions.get(player.level().dimension().identifier().toString());
                String scope=canvas==null?null:canvas.id;
                if(canvas!=null){
                    grid=canvas.protection.grid(canvas.area,Set.of());
                    zones=canvas.protection.zones(canvas.area);
                }
                var initial=new Frame("Start",0,List.of(),0,grid,zones,scope);
                Book book=!Files.notExists(file)?load(file):
                    new Book(1,0,1,List.of(initial));
                require(book.schema==1 && !book.history.isEmpty());
                var last=book.history.getFirst();
                validate(last.items);
                boolean edit=NativeCanvas.admin(src)&&WorldHealth.get().writable(src);
                boolean managed=canvas!=null||player.level()==c.server().overworld();
                var plans=managed?OceanCanvasPlanningData.get(player.level()):null;
                int index=0;
                String forecast="";
                String message=edit?"Ready":"Viewer";
                if(q.action.equals("read")){
                    index=Math.clamp(Integer.parseInt(q.body),0,book.history.size()-1);
                }else if(!edit)message="Operator and healthy storage required";
                else if(!q.revision.equals(Integer.toString(book.sequence)))message="Stale project. Reload first.";
                else if(q.action.equals("savedAtlas")){
                    try{
                        require(managed);
                        s.completedIdentity();
                        if(canvas!=null)canvas.identity();
                        Path root=Maintenance.folder(c.server());
                        RecoveryTransaction.check(root);
                        String[] args=switch(q.body){
                            case "start" -> new String[]{"atlas","saved",Integer.toString(player.getBlockX()>>4),
                                Integer.toString(player.getBlockZ()>>4),"15"};
                            case "status","cancel" -> new String[]{"atlas","saved",q.body};
                            default -> new String[]{"atlas","saved","confirm",UUID.fromString(q.body).toString()};
                        };
                        message=SavedAtlas.command(c.server(),root,args,canvas);
                        if(message.startsWith("Saved bookmarks "))book=load(file);
                    }catch(Exception ex){message="Saved search unavailable. Check canvas, project and storage.";}
                }
                else if(Set.of("bundle","bundleImages","timeline").contains(q.action)){
                    try{
                        ServerPlayNetworking.send(player,new Snapshot(true,q.action,bundle(c.server(),book,q.action.equals("timeline"))));
                        return;
                    }catch(IllegalArgumentException ex){message="Cannot export all sheets. Check size and plan versions.";}
                }
                else if(q.action.equals("preview")||q.action.equals("expand")){
                    try{
                        require(q.body.matches("[0-9 ]{7,32}"));
                        require(managed);
                        String world=player.level().dimension().identifier().toString();
                        boolean queue=q.action.equals("expand");
                        var ticket=previews.remove(player);
                        if(queue)require(ticket!=null&&ticket.expires>System.nanoTime()&&ticket.world.equals(world)&&ticket.delta.equals(q.body));
                        String token="";
                        if(canvas==null){
                            forecast=s.forecast(q.body,queue);
                        }else if(queue){
                            canvas.command(c.server(),("studio expand "+q.body.strip()+" "+ticket.token).split(" +"));
                        }else{
                            var estimate=canvas.forecast(c.server(),String.join(" ",q.body.strip().split(" +")));
                            forecast=estimate.summary();
                            token=estimate.token();
                        }
                        if(!queue)previews.put(player,new ExpansionPreview(world,q.body,token,System.nanoTime()+120_000_000_000L));
                        message=q.action.equals("expand")?"Queued. Back up, stop and restart with original settings.":"Preview based on saved chunks";
                    }catch(Exception failed){message="Refused. Check limits, pending work and disk.";}
                }
                else{
                    try{
                        var updated=change(book,operation,player.getName().getString(),grid,zones,scope);
                        Runnable apply=()->{};
                        if(operation.action.equals("import")){
                            var pack=unpack(operation.body);
                            require(managed&&(pack.plans==null||Objects.equals(pack.plans.dimension(),scope)));
                            apply=prepareBundle(c.server(),pack);
                        }
                        store(file,updated);
                        apply.run();
                        book=updated;
                        message="Saved";
                    }catch(IllegalArgumentException ex){message="Rejected. Check links, stages, text and limits.";}
                }
                var head=book.history.getFirst();
                var live=new Frame(head.event,head.time,head.items,head.active,grid,zones,scope);
                var sheet=plans==null?null:new PlanChannel.Sheet(plans.objects(),plans.referenceLayers(),scope);
                if(plans==null||plans.schema()!=OceanCanvasPlanningData.CURRENT_SCHEMA||JSON.toJson(sheet).length()>120000)sheet=null;
                String worldId;
                try(var input=new java.io.DataInputStream(Files.newInputStream(file.resolveSibling("creation.intent")))){
                    input.readInt();worldId=new UUID(input.readLong(),input.readLong()).toString();
                }
                var view=new View(book.sequence,book.next,index,book.history.size(),index==0?live:book.history.get(index),live,Expansion.bounds(canvas==null?area:canvas.area),forecast,sheet,worldId);
                String body=JSON.toJson(view);
                require(body.length()<=250000);
                ServerPlayNetworking.send(player,new Snapshot(edit,message,body));
            }catch(Exception ex){
                ServerPlayNetworking.send(player,new Snapshot(false,"Cannot access project data. Check storage and format.",""));
            }
        }));
    }
    static Book load(Path file)throws java.io.IOException{
        require(Files.size(file)<8_000_000);
        var book=JSON.fromJson(Files.readString(file),Book.class);
        return validateBook(book);
    }
    private static Book validateBook(Book book){
        require(book.schema==1 && book.next>0 && book.sequence>=0 && !book.history.isEmpty() && book.history.size()<=32);
        for(Frame f:book.history){
            require(validScope(f.dimension));
            require(f.event!=null&&f.event.length()<=512&&f.time>=0);
            require(f.active==0||f.items.stream().anyMatch(t->t.id==f.active&&t.kind==Kind.PROJECT));
            validate(f.items);
            require(f.grid.matches("[ELVC]+") && f.grid.length()<=1600 && f.zones.length()<=27200);
            require(f.zones.split(",",-1).length==f.grid.length());
            require(f.items.stream().allMatch(t->t.id<book.next));
        }
        return book;
    }
    static void store(Path file,Book updated)throws java.io.IOException{
        var tmp=Files.createTempFile(file.getParent(),"projects-", ".tmp");
        try{
            Files.writeString(tmp,JSON.toJson(updated));
            Files.move(tmp,file,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
        }finally{Files.deleteIfExists(tmp);}
    }
    static void require(boolean ok){if(!ok)throw new IllegalArgumentException();}
    static void validate(List<Item> items){
        require(items.size()<=128 && JSON.toJson(items).length()<=28000);
        Map<Integer,Item> ids=new HashMap<>();
        for(Item t:items){
            require(t.id>0 && ids.put(t.id,t)==null && t.kind!=null && t.stage!=null);
            require(validScope(t.dimension));
            require(t.title!=null && !t.title.isBlank() && t.title.length()<=48 && t.note!=null && t.note.length()<=192);
            require((t.title+t.note).chars().noneMatch(Character::isISOControl));
            require(Math.abs((long)t.x)<=10000 && Math.abs((long)t.z)<=10000 && t.y>=-64 && t.y<=319);
        }
        Set<Integer> done=new HashSet<>();
        for(Item t:items)visit(t,ids,new HashSet<>(),done);
    }
    private static void visit(Item t,Map<Integer,Item> ids,Set<Integer> path,Set<Integer> done){
        if(done.contains(t.id))return;
        require(path.add(t.id));
        var refs=t.requirements();
        refs.add(t.parent);
        refs.add(t.parentTask());
        require(t.info==null||t.kind==Kind.TASK||t.kind==Kind.PROJECT&&t.parentTask()==0);
        for(int ref:refs){
            if(ref==0)continue;
            Item other=ids.get(ref);
            require(other!=null);
            if(ref==t.parentTask()){
                require(other.kind==Kind.TASK&&other.parent==t.parent);
                if(finished(other))require(finished(t));
            }
            if(ref==t.parent){
                require(other.kind==Kind.PROJECT);
                if(finished(other) && (t.kind==Kind.TASK||t.kind==Kind.PROJECT))require(finished(t));
            }
            if((ref==t.needs||t.extraNeeds.contains(ref)) && finished(t))require(finished(other));
            visit(other,ids,path,done);
        }
        path.remove(t.id);done.add(t.id);
    }
    public record Package(String format,List<Item> items,int active,PlanChannel.Sheet plans,List<PlanChannel.Sheet> sheets,String timeline){
        public Package(String format,List<Item> items,int active,PlanChannel.Sheet plans,List<PlanChannel.Sheet> sheets){
            this(format,items,active,plans,sheets,null);
        }
        public Package(String format,List<Item> items,int active,PlanChannel.Sheet plans){this(format,items,active,plans,null);}
        public List<PlanChannel.Sheet> layers(){
            return sheets!=null?sheets:plans==null?List.of():List.of(plans);
        }
    }
    static String encodeHistory(Book book){
        try{
            var bytes=new java.io.ByteArrayOutputStream();
            try(var gzip=new java.util.zip.GZIPOutputStream(bytes)){
                gzip.write(JSON.toJson(book).getBytes(java.nio.charset.StandardCharsets.UTF_8));
            }
            return Base64.getEncoder().encodeToString(bytes.toByteArray());
        }catch(java.io.IOException e){throw new IllegalArgumentException(e);}
    }
    public static Book history(Package pack){
        try(var in=new java.util.zip.GZIPInputStream(new java.io.ByteArrayInputStream(Base64.getDecoder().decode(pack.timeline)))){
            byte[] data=in.readNBytes(8_000_000);
            require(data.length<8_000_000);
            Book book=validateBook(JSON.fromJson(new String(data,java.nio.charset.StandardCharsets.UTF_8),Book.class));
            require(book.next<1_000_000_000&&book.history.getFirst().items.equals(pack.items)
                &&book.history.getFirst().active==pack.active);
            return book;
        }catch(java.io.IOException|RuntimeException e){throw new IllegalArgumentException(e);}
    }
    private static String bundle(net.minecraft.server.MinecraftServer server,Book book,boolean history){
        Frame frame=book.history.getFirst();
        var sheets=new ArrayList<PlanChannel.Sheet>();
        for(var level:server.getAllLevels()){
            String scope=level==server.overworld()?null:level.dimension().identifier().toString();
            if(scope!=null&&!NativeCanvas.session().dimensions.containsKey(scope))continue;
            var data=OceanCanvasPlanningData.get(level);
            require(data.schema()==OceanCanvasPlanningData.CURRENT_SCHEMA);
            if(!data.objects().isEmpty()||!data.referenceLayers().isEmpty())
                sheets.add(new PlanChannel.Sheet(data.objects(),data.referenceLayers(),scope));
        }
        String body=JSON.toJson(new Package(history?"OceanCanvas/3":"OceanCanvas/2",frame.items,frame.active,null,sheets,history?encodeHistory(book):null));
        unpack(body);
        return body;
    }
    private static Runnable prepareBundle(net.minecraft.server.MinecraftServer server,Package pack){
        var edits=new ArrayList<Runnable>();
        for(var sheet:pack.layers()){
            var level=server.overworld();
            if(sheet.dimension()!=null){
                var canvas=NativeCanvas.session().dimensions.get(sheet.dimension());
                require(canvas!=null);
                try{level=canvas.level(server);}catch(java.io.IOException problem){throw new IllegalArgumentException(problem);}
            }
            edits.add(prepare(OceanCanvasPlanningData.get(level),sheet));
        }
        return ()->edits.forEach(Runnable::run);
    }
    static Runnable prepare(OceanCanvasPlanningData data,PlanChannel.Sheet incoming){
        if(incoming==null)return ()->{};
        require(data.schema()==OceanCanvasPlanningData.CURRENT_SCHEMA);
        var paths=new ArrayList<>(data.objects());
        var images=new ArrayList<>(data.referenceLayers());
        for(var item:incoming.paths()){
            var old=data.object(item.id());
            if(old==null)paths.add(item);
            else require(old.equals(item));
        }
        for(var item:incoming.images()){
            var old=data.referenceLayer(item.id());
            if(old==null)images.add(item);
            else require(old.equals(item));
        }
        PlanChannel.joints(paths);
        require(paths.size()<=128 && images.size()<=16 && JSON.toJson(new PlanChannel.Sheet(paths,images,incoming.dimension())).length()<=120000);
        return ()->{
            for(var item:incoming.paths())if(data.object(item.id())==null)data.putObject(item);
            for(var item:incoming.images())if(data.referenceLayer(item.id())==null)data.putReferenceLayer(item);
        };
    }
    static void checkSheet(PlanChannel.Sheet plans){
        require(validScope(plans.dimension()));
        PlanChannel.joints(plans.paths());
        require(plans.paths().size()<=128 && plans.images().size()<=16);
        Map<String,String> parents=new HashMap<>();
        for(var item:plans.paths()){
            PlanChannel.validate(item);
            require(JSON.toJson(item).length()<=16000&&parents.put(item.id(),item.parentId())==null);
        }
        for(String key:parents.keySet()){
            Set<String> seen=new HashSet<>();
            while(!key.isEmpty()){
                require(seen.add(key)&&parents.containsKey(key));
                key=parents.get(key);
            }
        }
        Set<String> ids=new HashSet<>();
        for(var image:plans.images()){
            PlanChannel.validate(image);
            require(JSON.toJson(image).length()<=16000&&ids.add(image.id()));
        }
    }
    public static Package unpack(String json){
        require(json.length()<=150000 && json.getBytes(java.nio.charset.StandardCharsets.UTF_8).length<=480000);
        var pack=JSON.fromJson(json,Package.class);
        require(pack!=null&&pack.items!=null);
        if(pack.timeline!=null){
            require("OceanCanvas/3".equals(pack.format)&&pack.sheets!=null&&pack.plans==null);
            history(pack);
        }else require("OceanCanvas/1".equals(pack.format)&&pack.sheets==null
                ||"OceanCanvas/2".equals(pack.format)&&pack.sheets!=null&&pack.plans==null);
        validate(pack.items);
        var scopes=new HashSet<String>();
        boolean content=pack.timeline!=null||!pack.items.isEmpty();
        for(var sheet:pack.layers()){
            require(sheet!=null&&scopes.add(sheet.worldKey()));
            checkSheet(sheet);
            require(JSON.toJson(sheet).length()<=120000);
            content|=!sheet.paths().isEmpty()||!sheet.images().isEmpty();
        }
        require(content);
        require(pack.active==0||pack.items.stream().anyMatch(i->i.id==pack.active&&i.kind==Kind.PROJECT));
        return pack;
    }
    public static boolean finished(Item t){return t.stage==RegionStage.COMPLETE||t.stage==RegionStage.ARCHIVED;}
    static Book change(Book book,Request q,String actor,String grid,String zones){
        return change(book,q,actor,grid,zones,null);
    }
    static Book change(Book book,Request q,String actor,String grid,String zones,String scope){
        var history=new ArrayList<>(book.history);
        var last=history.getFirst();
        var items=new ArrayList<>(last.items);
        int next=book.next,active=last.active;
        String event=q.action;
        switch(q.action){
            case "import" -> {
                var pack=unpack(q.body);
                if(pack.timeline!=null){
                    require(book.next==1&&book.sequence==0&&book.history.size()==1&&last.items.isEmpty());
                    var source=history(pack);
                    return new Book(1,1,source.next,source.history);
                }
                Map<Integer,Integer> ids=new HashMap<>();
                ids.put(0,0);
                for(var t:pack.items)ids.put(t.id,next++);
                for(var t:pack.items)items.add(new Item(ids.get(t.id),t.kind,t.title,t.note,t.x,t.y,t.z,
                    ids.get(t.parent),ids.get(t.needs),t.stage,t.extraNeeds.stream().map(ids::get).toList(),t.info==null?null:t.info.parent(ids.get(t.parentTask())),t.dimension));
                if(active==0)active=ids.get(pack.active);
                event+=" "+pack.items.size()+" records";
            }
            case "save" -> {
                Item t=JSON.fromJson(q.body,Item.class);
                require(t!=null);
                if(t.id==next)next++;
                else require(items.removeIf(i->i.id==t.id));
                items.add(t);
                event+=" #"+t.id+" "+t.title;
            }
            case "remove" -> {
                int id=Integer.parseInt(q.body);
                require(items.removeIf(i->i.id==id));
                if(active==id)active=0;
                event+=" #"+id;
            }
            case "focus" -> {
                int id=Integer.parseInt(q.body);
                require(items.stream().anyMatch(i->i.id==id&&i.kind==Kind.PROJECT));
                active=id;event+=" #"+id;
            }
            case "snapshot" -> {
                require(!q.body.isBlank() && q.body.length()<=48);
                event=q.body;
            }
            case "restore" -> {
                int n=Integer.parseInt(q.body);
                require(n>0 && n<history.size());
                var prior=history.get(n);
                items=new ArrayList<>(prior.items);active=prior.active;
                event+=" "+prior.time;
            }
            default -> throw new IllegalArgumentException();
        }
        validate(items);
        history.addFirst(new Frame(actor+" / "+event,System.currentTimeMillis(),items,active,grid,zones,scope));
        if(history.size()>32)history.removeLast();
        return new Book(1,book.sequence+1,next,history);
    }
}
