package net.oceancanvas.v2;

import com.google.gson.Gson;
import java.nio.charset.StandardCharsets;
import java.util.*;
import net.fabricmc.fabric.api.networking.v1.*;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

import net.oceancanvas.mod.project.OceanCanvasPlanningData;
import net.oceancanvas.mod.project.OceanCanvasPlanningData.*;

/** Metadata only. No client paths, image bytes, or terrain writes. */
public final class PlanChannel {
    public static final Gson JSON=new Gson();
    public record Sheet(List<PlanningObject> paths,List<ReferenceLayer> images,String dimension){
        public Sheet(List<PlanningObject> paths,List<ReferenceLayer> images){this(paths,images,null);}
        public String worldKey(){return dimension==null?"minecraft:overworld":dimension;}
    }
    public record Request(String action,String revision,String body) implements CustomPacketPayload {
        public static final Type<Request> TYPE=new Type<>(Identifier.fromNamespaceAndPath("oceancanvas","plan_request"));
        public Type<Request> type(){return TYPE;}
    }
    public record Snapshot(boolean edit,String message,String body) implements CustomPacketPayload {
        public static final Type<Snapshot> TYPE=new Type<>(Identifier.fromNamespaceAndPath("oceancanvas","plan_state"));
        public Type<Snapshot> type(){return TYPE;}
        public String revision(){return UUID.nameUUIDFromBytes(body.getBytes(StandardCharsets.UTF_8)).toString();}
    }
    public static void register(){
        PayloadTypeRegistry.serverboundPlay().register(Request.TYPE,StreamCodec.<RegistryFriendlyByteBuf,Request>of(
            (b,r)->{b.writeUtf(r.action,12);b.writeUtf(r.revision,36);b.writeUtf(r.body,16000);},
            b->new Request(b.readUtf(12),b.readUtf(36),b.readUtf(16000))));
        PayloadTypeRegistry.clientboundPlay().register(Snapshot.TYPE,StreamCodec.<RegistryFriendlyByteBuf,Snapshot>of(
            (b,r)->{b.writeBoolean(r.edit);b.writeUtf(r.message,150);b.writeUtf(r.body,120000);},
            b->new Snapshot(b.readBoolean(),b.readUtf(150),b.readUtf(120000))));
        if(!NativeCanvas.enabled())return;
        ServerPlayNetworking.registerGlobalReceiver(Request.TYPE,(q,c)->c.server().execute(()->{
            var player=c.player();
            if(player.hasDisconnected() || !ServerPlayNetworking.canSend(player,Snapshot.TYPE))return;
            var src=player.createCommandSourceStack();
            var w=player.level();
            String scope=w==c.server().overworld()?null:w.dimension().identifier().toString();
            if(scope!=null&&!NativeCanvas.session().dimensions.containsKey(scope)){
                ServerPlayNetworking.send(player,new Snapshot(false,"Planning requires an OceanCanvas dimension.",
                    JSON.toJson(new Sheet(List.of(),List.of(),scope))));
                return;
            }
            var data=OceanCanvasPlanningData.get(w);
            boolean edit=data.schema()==OceanCanvasPlanningData.CURRENT_SCHEMA && NativeCanvas.admin(src)&&WorldHealth.get().writable(src);
            String body=JSON.toJson(new Sheet(data.objects(),data.referenceLayers(),scope));
            if(body.length()>120000){
                ServerPlayNetworking.send(player,new Snapshot(false,"Existing plan exceeds sync capacity. No edits allowed.",JSON.toJson(new Sheet(List.of(),List.of(),scope))));
                return;
            }
            var current=new Snapshot(edit,"",body);
            if(q.action.equals("overlay")){
                ServerPlayNetworking.send(player,new Snapshot(false,"Overlay",body));return;
            }
            if(q.action.equals("read")){
                ServerPlayNetworking.send(player,current);return;
            }
            String message;
            if(!edit)message="Operator and healthy storage required";
            else if(!q.revision.equals(current.revision()))message="Stale plan. Reload before saving.";
            else try{
                edit(data,q,scope);
                message="Saved";
                body=JSON.toJson(new Sheet(data.objects(),data.referenceLayers(),scope));
            }catch(RuntimeException ex){message="Edit refused. Check bounds, size and locks.";}
            ServerPlayNetworking.send(player,new Snapshot(edit,message,body));
        }));
    }
    private static void require(boolean ok){if(!ok)throw new IllegalArgumentException();}
    private static boolean inside(int x,int z){return x>=-10000&&x<=10000&&z>=-10000&&z<=10000;}
    public static void validate(PlanningObject o){
        require(o.id().matches("v_[a-f0-9]{32}") && o.name().length()<=48 && !o.points().isEmpty() && o.points().size()<=512);
        require(o.points().stream().allMatch(p->inside(p.x(),p.z())) && o.widthBlocks()>=1 && o.widthBlocks()<=256);
        require(o.scenarioId().matches("[a-z0-9_-]{0,24}") && o.elevationProfile().size()<=64);
        require(o.parentId().isEmpty()||o.parentId().matches("v_[a-f0-9]{32}"));
        for(String instruction:o.guideData().split(";")){
            if(instruction.equals("SMOOTH")||instruction.isEmpty())continue;
            if(instruction.matches("(START|END)=[a-zA-Z0-9_-]{1,24}")){
                require(o.points().size()>=2);
                continue;
            }
            if(instruction.startsWith("BEZIER=")){
                for(String handle:instruction.substring(7).split("/")){
                    var f=handle.split(",");
                    require(f.length==5 && Integer.parseInt(f[0])>=0 && Integer.parseInt(f[0])<512);
                    for(int i=1;i<5;i++)require(Math.abs((long)Integer.parseInt(f[i]))<=10000);
                }
            }else{
                require(instruction.startsWith("VARWIDTH=")||instruction.startsWith("CLIFF_Y="));
                String[] args=instruction.substring(instruction.indexOf('=')+1).split(",");
                require(args.length==2);
                for(String a:args){
                    int n=Integer.parseInt(a);
                    require(instruction.startsWith("VAR")?n>0&&n<=256:n>=-64&&n<=319);
                }
            }
        }
        double prev=-1;
        for(var e:o.elevationProfile()){
            require(e.along()>prev&&e.along()>=0&&e.along()<=1&&e.y()>=-64&&e.y()<320);
            prev=e.along();
        }
    }
    public static void validate(ReferenceLayer r){
        require(r.id().matches("r_[a-f0-9]{32}") && r.assetId().matches("[a-f0-9]{64}") && r.name().length()<=48);
        require(inside(r.minX(),r.minZ())&&inside(r.maxX(),r.maxZ())&&r.minX()<r.maxX()&&r.minZ()<r.maxZ());
        require(Double.isFinite(r.opacity()) && Double.isFinite(r.rotationDegrees()) && Math.abs(r.rotationDegrees())<=360);
        require(r.registrationPoints().size()!=1 && r.registrationPoints().size()<=4);
        for(var p:r.registrationPoints())require(inside(p.worldX(),p.worldZ()) && p.imageX()>=0 && p.imageX()<=32768 && p.imageY()>=0 && p.imageY()<=32768);
    }
    private static String joint(PlanningObject v,String key){
        if(v==null)return "";
        String result="";
        for(String entry:v.guideData().split(";"))if(entry.startsWith(key+"=")){
            require(result.isEmpty());result=entry.substring(key.length()+1);
        }
        return result;
    }
    private static Point tip(PlanningObject v,String key){
        return key.equals("START")?v.points().getFirst():v.points().getLast();
    }
    static Map<String,Point> joints(List<PlanningObject> paths){
        Map<String,Point> anchors=new HashMap<>();
        for(var v:paths)for(String key:List.of("START","END")){
            String tag=joint(v,key);
            if(!tag.isEmpty()){
                var pt=tip(v,key);
                var prior=anchors.putIfAbsent(tag,pt);
                require(prior==null||prior.equals(pt));
            }
        }
        return anchors;
    }
    private static PlanningObject snap(PlanningObject v,Map<String,Point> anchors){
        var pts=new ArrayList<>(v.points());
        for(String key:List.of("START","END")){
            Point pt=anchors.get(joint(v,key));
            if(pt!=null)pts.set(key.equals("START")?0:pts.size()-1,pt);
        }
        if(pts.equals(v.points()))return v;
        require(!v.locked());
        var json=JSON.toJsonTree(v).getAsJsonObject();
        json.add("points",JSON.toJsonTree(pts));
        var result=JSON.fromJson(json,PlanningObject.class);
        validate(result);
        return result;
    }
    private static boolean unlockOnly(Object old,Object next){
        var item=JSON.toJsonTree(old).getAsJsonObject();
        item.addProperty("locked",false);
        return item.equals(JSON.toJsonTree(next));
    }
    static void edit(OceanCanvasPlanningData data,Request q){edit(data,q,null);}
    private static void edit(OceanCanvasPlanningData data,Request q,String scope){
        var paths=new ArrayList<>(data.objects());
        var refs=new ArrayList<>(data.referenceLayers());
        boolean remove=q.action.startsWith("drop");
        Runnable commit;
        switch(q.action){
            case "parts" -> {
                var parts=JSON.fromJson(q.body,PlanningObject[].class);
                require(parts.length>=2&&parts.length<=128);
                var ids=new HashSet<String>();
                for(var v:parts){
                    validate(v);
                    require(!v.locked()&&v.guideData().isEmpty()&&ids.add(v.id())&&data.object(v.id())==null);
                    require(v.points().size()>=3);
                    paths.add(v);
                }
                commit=()->data.replaceObjects(paths);
            }
            case "path","dropPath" -> {
                var v=JSON.fromJson(q.body,PlanningObject.class);
                validate(v);
                var old=data.object(v.id());
                if(old!=null && old.locked())require(!remove && !v.locked() && unlockOnly(old,v));
                paths.remove(old);
                if(!remove){
                    var anchors=joints(paths);
                    for(String key:List.of("START","END")){
                        String tag=joint(v,key);
                        if(!tag.isEmpty()&&tag.equals(joint(old,key)))anchors.put(tag,tip(v,key));
                    }
                    paths.replaceAll(other->snap(other,anchors));
                    paths.add(snap(v,anchors));
                    joints(paths);
                }
                commit=()->data.replaceObjects(paths);
            }
            case "image","dropImage" -> {
                var r=JSON.fromJson(q.body,ReferenceLayer.class);
                validate(r);
                var old=data.referenceLayer(r.id());
                if(old!=null && old.locked())require(!remove && !r.locked() && unlockOnly(old,r));
                refs.remove(old);
                if(!remove)refs.add(r);
                commit=()->{if(remove)data.removeReferenceLayer(r.id());else data.putReferenceLayer(r);};
            }
            default -> throw new IllegalArgumentException();
        }
        for(var item:paths){
            var seen=new HashSet<String>();
            String parent=item.parentId();
            while(!parent.isEmpty()){
                require(seen.add(parent));
                String key=parent;
                parent=paths.stream().filter(v->v.id().equals(key)).findFirst().orElseThrow().parentId();
            }
        }
        require(paths.size()<=128 && refs.size()<=16 && JSON.toJson(new Sheet(paths,refs,scope)).length()<=120000);
        commit.run();
    }
}