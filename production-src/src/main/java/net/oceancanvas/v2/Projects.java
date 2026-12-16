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

public final class Projects {
    public enum Kind { PROJECT, TASK, JOURNAL, BOOKMARK }
    public record Item(int id,Kind kind,String title,String note,int x,int y,int z,int parent,int needs,RegionStage stage){}
    public record Frame(String event,long time,List<Item> items,int active,String grid,String zones){}
    public record Book(int schema,int sequence,int next,List<Frame> history){}
    public record View(int sequence,int next,int index,int count,Frame frame,Frame current){}
    public static final Gson JSON=new Gson();
    public record Request(String action,String revision,String body) implements CustomPacketPayload {
        public static final Type<Request> TYPE=new Type<>(Identifier.fromNamespaceAndPath("oceancanvas","project_request"));
        public Type<Request> type(){return TYPE;}
    }
    public record Snapshot(boolean edit,String message,String body) implements CustomPacketPayload {
        public static final Type<Snapshot> TYPE=new Type<>(Identifier.fromNamespaceAndPath("oceancanvas","project_state"));
        public Type<Snapshot> type(){return TYPE;}

    }
    public static void register(){
        PayloadTypeRegistry.serverboundPlay().register(Request.TYPE,StreamCodec.<RegistryFriendlyByteBuf,Request>of(
            (b,r)->{b.writeUtf(r.action,12);b.writeUtf(r.revision,36);b.writeUtf(r.body,16000);},
            b->new Request(b.readUtf(12),b.readUtf(36),b.readUtf(16000))));
        PayloadTypeRegistry.clientboundPlay().register(Snapshot.TYPE,StreamCodec.<RegistryFriendlyByteBuf,Snapshot>of(
            (b,r)->{b.writeBoolean(r.edit);b.writeUtf(r.message,150);b.writeUtf(r.body,120000);},
            b->new Snapshot(b.readBoolean(),b.readUtf(150),b.readUtf(120000))));
        if(!NativeCanvas.enabled())return;
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(server->{
            if(server.getTickCount()%6000!=0)return;
            var path=server.getWorldPath(LevelResource.ROOT).resolve("oceancanvas-native/projects-v1.json");
            if(!Files.isRegularFile(path))return;
            try{
                if(!WorldHealth.get().writable())return;
                var s=NativeCanvas.session();
                var area=NativeCanvas.geometry();
                var book=load(path);
                var head=book.history.getFirst();
                String grid=s.protection.grid(area,s.vanilla),zones=s.protection.zones(area);
                if(!head.grid.equals(grid)||!head.zones.equals(zones))
                    store(path,change(book,new Request("snapshot","","Region change"),"Server",grid,zones));
            }catch(Exception ex){
                System.getLogger("OceanCanvas").log(System.Logger.Level.WARNING,"Project map checkpoint skipped",ex);
            }
        });
        ServerPlayNetworking.registerGlobalReceiver(Request.TYPE,(q,c)->c.server().execute(()->{
            var player=c.player();
            if(player.hasDisconnected() || !ServerPlayNetworking.canSend(player,Snapshot.TYPE))return;
            var src=player.createCommandSourceStack();
            try{
                var file=c.server().getWorldPath(LevelResource.ROOT).resolve("oceancanvas-native/projects-v1.json");
                var s=NativeCanvas.session();
                var area=NativeCanvas.geometry();
                String grid=s.protection.grid(area,s.vanilla),zones=s.protection.zones(area);
                var initial=new Frame("Start",0,List.of(),0,grid,zones);
                Book book=!Files.notExists(file)?load(file):
                    new Book(1,0,1,List.of(initial));
                require(book.schema==1 && !book.history.isEmpty());
                var last=book.history.getFirst();
                validate(last.items);
                boolean edit=NativeCanvas.admin(src)&&WorldHealth.get().writable(src);
                int index=0;
                String message=edit?"Ready":"Viewer";
                if(q.action.equals("read")){
                    index=Math.clamp(Integer.parseInt(q.body),0,book.history.size()-1);
                }else if(!edit)message="Operator and healthy storage required";
                else if(!q.revision.equals(Integer.toString(book.sequence)))message="Stale project. Reload first.";
                else{
                    try{
                        var updated=change(book,q,player.getName().getString(),grid,zones);
                        store(file,updated);
                        book=updated;
                        message="Saved";
                    }catch(IllegalArgumentException ex){message="Rejected. Check links, stages, text and limits.";}
                }
                var head=book.history.getFirst();
                var live=new Frame(head.event,head.time,head.items,head.active,grid,zones);
                var view=new View(book.sequence,book.next,index,book.history.size(),index==0?live:book.history.get(index),live);
                String body=JSON.toJson(view);
                require(body.length()<=120000);
                ServerPlayNetworking.send(player,new Snapshot(edit,message,body));
            }catch(Exception ex){
                ServerPlayNetworking.send(player,new Snapshot(false,"Cannot access project data. Check storage and format.",""));
            }
        }));
    }
    static Book load(Path file)throws java.io.IOException{
        require(Files.size(file)<8_000_000);
        var book=JSON.fromJson(Files.readString(file),Book.class);
        require(book.schema==1 && book.next>0 && book.sequence>=0 && !book.history.isEmpty() && book.history.size()<=32);
        for(Frame f:book.history){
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
        for(int ref:new int[]{t.parent,t.needs}){
            if(ref==0)continue;
            Item other=ids.get(ref);
            require(other!=null);
            if(ref==t.parent){
                require(other.kind==Kind.PROJECT);
                if(finished(other) && (t.kind==Kind.TASK||t.kind==Kind.PROJECT))require(finished(t));
            }
            if(ref==t.needs && finished(t))require(finished(other));
            visit(other,ids,path,done);
        }
        path.remove(t.id);done.add(t.id);
    }
    public static boolean finished(Item t){return t.stage==RegionStage.COMPLETE||t.stage==RegionStage.ARCHIVED;}
    static Book change(Book book,Request q,String actor,String grid,String zones){
        var history=new ArrayList<>(book.history);
        var last=history.getFirst();
        var items=new ArrayList<>(last.items);
        int next=book.next,active=last.active;
        String event=q.action;
        switch(q.action){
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
        history.addFirst(new Frame(actor+" / "+event,System.currentTimeMillis(),items,active,grid,zones));
        if(history.size()>32)history.removeLast();
        return new Book(1,book.sequence+1,next,history);
    }
}
