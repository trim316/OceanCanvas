package net.oceancanvas.mod.planning;

import java.util.*;
import java.util.stream.Collectors;
import net.fabricmc.fabric.api.client.networking.v1.*;
import net.minecraft.client.Minecraft;
import net.oceancanvas.mod.gui.PlanningScreen;
import net.oceancanvas.mod.network.OceanCanvasZoneClientCache.*;
import net.oceancanvas.mod.project.OceanCanvasPlanningData.*;
import net.oceancanvas.v2.PlanChannel;
import net.oceancanvas.v2.PlanChannel.*;

public final class NativePlans {
    private static volatile List<PlanningVector> vectors=List.of();
    private static volatile List<PlanningReference> images=List.of();
    private static volatile Map<String,int[]> clips=Map.of();
    public static int[] clip(String id){return clips.get(id);}
    public static int[] clip(ReferenceLayer r){
        String[] notes=r.notes().split("#");
        if(notes.length!=2)return null;
        try{
            int[] c=Arrays.stream(notes[1].split(",")).mapToInt(Integer::parseInt).toArray();
            if(c.length==4&&c[0]<c[2]&&c[1]<c[3]&&c[0]>=-10000&&c[1]>=-10000&&c[2]<=10000&&c[3]<=10000)return c;
        }catch(NumberFormatException ignored){}
        return null;
    }
    private static volatile long generation;
    public static String scenario="";
    public static List<PlanningVector> vectors(){return vectors;}
    public static List<PlanningReference> images(){return images;}
    public static long generation(){return generation;}
    public static PlanningReference ref(ReferenceLayer r){
        String ties=r.registrationPoints().stream().map(a->a.imageX()+","+a.imageY()+","+a.worldX()+","+a.worldZ()).collect(Collectors.joining(";"));
        return new PlanningReference(r.id(),r.name(),r.assetId(),r.visible(),r.opacity(),r.locked(),
            r.minX(),r.minZ(),r.maxX(),r.maxZ(),r.rotationDegrees(),r.drawOrder(),ties);
    }
    private static String loadedKey="",lastKey="";
    public static boolean matches(String key){return key.equals(loadedKey);}
    private static void clear(){
        scenario="";
        OceanCanvasBlueprintOverlay.clearOperationPreview();
        show(new Sheet(List.of(),List.of()));
        loadedKey="";
    }
    public static void show(Sheet sheet){
        loadedKey=sheet.worldKey();
        vectors=sheet.paths().stream().map(o->new PlanningVector(o.id(),o.type(),o.name(),o.visible(),o.locked(),
            o.drawOrder(),o.parentId(),o.points().stream().map(a->a.x()+","+a.z()).collect(Collectors.joining(";")),
            o.strokeArgb(),o.fillArgb(),o.widthBlocks(),o.scenarioId(),o.implemented(),
            o.elevationProfile().stream().map(e->e.along()+","+e.y()).collect(Collectors.joining(";")),o.guideData())).toList();
        Map<String,int[]> next=new HashMap<>();
        for(var r:sheet.images()){
            var c=clip(r);
            if(c!=null)next.put(r.id(),c);
        }
        clips=Map.copyOf(next);
        images=sheet.images().stream().map(NativePlans::ref).toList();
        generation++;
    }
    public static void register(){
        OceanCanvasBlueprintOverlay.register();
        ClientPlayConnectionEvents.DISCONNECT.register((handler,mc)->{
            lastKey="";
            clear();
            OceanCanvasBlueprintOverlay.setEnabled(false);
            mc.execute(OceanCanvasReferenceTextureCache::clear);
        });
        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(mc->{
            if(mc.level==null||mc.player==null||mc.getConnection()==null)return;
            String key=mc.level.dimension().identifier().toString();
            if(key.equals(lastKey))return;
            boolean moved=!lastKey.isEmpty();
            lastKey=key;
            if(!moved)return;
            clear();
            if(mc.gui.screen() instanceof PlanningScreen)mc.gui.setScreen(null);
            if(OceanCanvasBlueprintOverlay.enabled()&&ClientPlayNetworking.canSend(Request.TYPE))
                ClientPlayNetworking.send(new Request("overlay","",""));
        });
        ClientPlayNetworking.registerGlobalReceiver(Snapshot.TYPE,(p,ctx)->ctx.client().execute(()->{
            var mc=ctx.client();
            if(mc.player==null||mc.level==null)return;
            var screen=mc.gui.screen() instanceof PlanningScreen editor?editor:null;
            boolean refresh=p.message().equals("Overlay");
            if(!refresh&&screen==null)return;
            try{
                Sheet s=PlanChannel.JSON.fromJson(p.body(),Sheet.class);
                if(!s.worldKey().equals(mc.level.dimension().identifier().toString()))return;
                if(s.paths().size()>128 || s.images().size()>16)throw new IllegalArgumentException();
                s.paths().forEach(PlanChannel::validate);
                s.images().forEach(PlanChannel::validate);
                show(s);
                if(!refresh)screen.receive(p,s);
            }catch(RuntimeException ex){if(screen!=null)screen.error("Unsupported plan. Original data preserved.");}
        }));
    }
}