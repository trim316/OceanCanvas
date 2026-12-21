package net.oceancanvas.v2;

import java.util.*;
import java.nio.file.*;
import java.io.IOException;
import net.minecraft.server.MinecraftServer;
import net.oceancanvas.mod.project.OceanCanvasPlanningData;
import net.oceancanvas.mod.project.OceanCanvasPlanningData.*;
import static java.nio.charset.StandardCharsets.UTF_8;
import static net.oceancanvas.v2.PlanChannel.JSON;

final class LegacyPlan {
    private static String id(String prefix,String value){
        if(value.isEmpty()||value.matches(prefix+"_[a-f0-9]{32}"))return value;
        return prefix+"_"+UUID.nameUUIDFromBytes(value.getBytes(UTF_8)).toString().replace("-","");
    }
    static String run(MinecraftServer server,Path root,String[] args)throws Exception{
        return run(server,root,args,null);
    }
    static String run(MinecraftServer server,Path root,String[] args,StudioCanvas canvas)throws Exception{
        var data=OceanCanvasPlanningData.get(canvas==null?server.overworld():canvas.level(server));
        String scope=canvas==null?null:canvas.id;
        if(data.schema()>OceanCanvasPlanningData.CURRENT_SCHEMA)throw new IOException("Newer plan");
        var old=new PlanChannel.Sheet(data.objects(),data.referenceLayers(),scope);
        if(old.paths().size()>128||old.images().size()>16)throw new IOException("Oversize plan");
        var paths=new ArrayList<PlanningObject>();
        var images=new ArrayList<ReferenceLayer>();
        var ids=new HashSet<String>();
        for(var p:old.paths()){
            var json=JSON.toJsonTree(p).getAsJsonObject();
            json.addProperty("id",id("v",p.id()));
            json.addProperty("parentId",id("v",p.parentId()));
            if(p.widthBlocks()==0)json.addProperty("widthBlocks",1);
            var next=JSON.fromJson(json,PlanningObject.class);
            PlanChannel.validate(next);
            if(!ids.add(next.id()))throw new IOException("Duplicate path");
            paths.add(next);
        }
        for(var p:paths)if(!p.parentId().isEmpty()&&!ids.contains(p.parentId()))throw new IOException("Missing parent");
        for(var r:old.images()){
            var json=JSON.toJsonTree(r).getAsJsonObject();
            json.addProperty("id",id("r",r.id()));
            var next=JSON.fromJson(json,ReferenceLayer.class);
            PlanChannel.validate(next);
            if(!ids.add(next.id()))throw new IOException("Duplicate image");
            images.add(next);
        }
        var result=new PlanChannel.Sheet(paths,images,scope);
        Projects.checkSheet(result);
        if(JSON.toJson(result).length()>120000)throw new IOException("Oversize plan");
        if(result.equals(old)&&data.schema()==2)return "Plan already current";
        String archive=JSON.toJson(Map.of("schema",data.schema(),"sheet",old));
        String token=UUID.nameUUIDFromBytes(archive.getBytes(UTF_8)).toString();
        if(args.length==1)return "Migrate "+paths.size()+" paths and "+images.size()+" references. Confirm "+token;
        if(args.length!=2||!args[1].equals(token))throw new IOException("Stale migration");
        Expansion.publish(root.resolve("legacy-"+UUID.randomUUID()+".json"),archive.getBytes(UTF_8));
        data.installMigration(paths,images);
        if(!server.saveEverything(true,true,true))throw new IOException("Check server save");
        return "Plan migrated "+paths.size();
    }
}
