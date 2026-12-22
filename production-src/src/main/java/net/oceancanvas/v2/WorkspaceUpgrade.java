package net.oceancanvas.v2;

import java.io.*;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;
import java.util.zip.*;
import net.minecraft.nbt.*;
import net.oceancanvas.mod.project.OceanCanvasProjectData.RegionStage;
import static net.oceancanvas.v2.Projects.*;
import static java.nio.charset.StandardCharsets.UTF_8;

final class WorkspaceUpgrade {
    static final List<String> SOURCES=List.of("workspace_data","atlas_routes","plan_library",
        "forever_world_data","forever_world_stewardship","metadata_snapshots","pipeline_snapshots",
        "p1w3_evidence","p1w4_stewardship","p4_planning_data","p5_pipeline_data","program_p6_p9","boundary_canary");
    private final List<Item> items;
    private final Map<String,Integer> ids=new TreeMap<>();
    private int next,active;
    private WorkspaceUpgrade(Book b){
        var head=b.history().getFirst();
        items=new ArrayList<>(head.items());next=b.next();active=head.active();
    }
    static String text(CompoundTag t,String key){return t.getStringOr(key,"");}
    static String fit(String s,int max){
        s=s.replaceAll("\\p{Cntrl}"," ").strip();
        return s.length()>max?s.substring(0,max-1)+"~":s;
    }
    static int coord(CompoundTag t,String key,int fallback){
        return (int)Math.floor(t.getDoubleOr(key,fallback));
    }
    private int ref(String key,String raw)throws IOException{
        if(raw.isEmpty())return 0;
        var id=ids.get(key+"/"+raw);
        if(id==null)throw new IOException("Unresolved "+key+" link "+raw);
        return id;
    }
    private TaskInfo details(CompoundTag task)throws IOException{
        var checks=new ArrayList<Check>();
        for(var row:task.getListOrEmpty("checklist")){
            var c=row.asCompound().orElseThrow();
            checks.add(new Check(text(c,"id"),text(c,"text"),c.getBooleanOr("complete",false)));
        }
        int parent=ref("tasks",text(task,"parentTaskId"));
        if(parent==0&&checks.isEmpty()&&List.of("priority","weight","phaseId","planningObjectId","regionName").stream().noneMatch(task::contains))return null;
        return new TaskInfo(parent,task.getIntOr("priority",1),task.getDoubleOr("weight",1),text(task,"phaseId"),
            text(task,"planningObjectId"),text(task,"regionName"),checks);
    }
    private void add(int id,Kind kind,String title,String note,CompoundTag t,int parent,int needs){
        var stage=switch(text(t,"status").toUpperCase(Locale.ROOT)){
            case "DONE","COMPLETE","COMPLETED" -> RegionStage.COMPLETE;
            case "ARCHIVED" -> RegionStage.ARCHIVED;
            case "IN_PROGRESS","ACTIVE" -> RegionStage.TERRAIN_CONSTRUCTION;
            default -> RegionStage.RESERVED;
        };
        items.add(new Item(id,kind,fit(title,48),fit(note,192),coord(t,"x",coord(t,"centerX",0)),coord(t,"y",63),
            coord(t,"z",coord(t,"centerZ",0)),parent,needs,stage));
    }
    private static TaskInfo progress(CompoundTag project){
        var checks=new ArrayList<Check>();
        for(String group:List.of("phases","milestoneRecords","blockers","milestones")){
            for(var row:project.getListOrEmpty(group)){
                if(group.equals("milestones")){
                    String title=row.asString().orElseThrow();
                    if(!title.isBlank())checks.add(new Check("legacy-"+checks.size(),"Milestone "+title,false));
                    continue;
                }
                var t=row.asCompound().orElseThrow();
                boolean blocker=group.equals("blockers");
                String label=blocker?"Blocker ":group.equals("phases")?"Phase ":"Milestone ";
                String summary=label+text(t,blocker?"text":"name");
                for(String field:List.of("phaseId","taskId","scopeType","scopeId","targetDate","notes","status"))
                    if(!text(t,field).isBlank())summary+=" "+field+"="+text(t,field);
                if(t.contains("progress"))summary+=" progress="+t.getIntOr("progress",0);
                boolean complete=blocker?t.getBooleanOr("resolved",false):
                    Set.of("COMPLETE","COMPLETED","DONE").contains(text(t,"status").toUpperCase(Locale.ROOT));
                checks.add(new Check(group+"/"+text(t,"id"),summary,complete));
            }
        }
        return checks.isEmpty()?null:new TaskInfo(0,1,1,"",String.join(",",project.getListOrEmpty("planningObjectIds").stream()
            .map(t->t.asString().orElseThrow()).toList()),text(project,"regionName"),checks);
    }
    private void workspace(CompoundTag data)throws IOException{
        if(data.getIntOr("schema",1)>7)throw new IOException("Newer workspace");
        for(String key:List.of("projects","tasks"))for(var entry:data.getListOrEmpty(key)){
            var t=entry.asCompound().orElseThrow();
            String id=text(t,"id");
            if(id.isEmpty()||ids.put(key+"/"+id,next++)!=null)throw new IOException("Duplicate workspace ID");
        }
        for(var entry:data.getListOrEmpty("projects")){
            var t=entry.asCompound().orElseThrow();
            int id=ref("projects",text(t,"id"));
            add(id,Kind.PROJECT,text(t,"name"),text(t,"notes"),t,ref("projects",text(t,"parentProjectId")),0);
            items.add(items.removeLast().details(progress(t)));
            if(text(t,"id").equals(text(data,"activeWorkProject")))active=id;
        }
        for(var entry:data.getListOrEmpty("tasks")){
            var t=entry.asCompound().orElseThrow();
            var deps=t.getListOrEmpty("dependencies");
            var links=new LinkedHashSet<Integer>();
            for(var dep:deps){
                int key=ref("tasks",dep.asString().orElseThrow());
                if(key==0)throw new IOException("Empty dependency");
                links.add(key);
            }
            int needs=links.isEmpty()?0:links.removeFirst();
            String note=text(t,"notes");
            add(ref("tasks",text(t,"id")),Kind.TASK,text(t,"title"),note,t,ref("projects",text(t,"projectId")),needs);
            var a=items.removeLast();
            items.add(new Item(a.id(),a.kind(),a.title(),a.note(),a.x(),a.y(),a.z(),a.parent(),a.needs(),a.stage(),List.copyOf(links),details(t)));
        }
        for(String key:List.of("journal","viewpoints","atlasFeatures","scenarios","nextSession"))
            for(var entry:data.getListOrEmpty(key)){
                var t=entry.asCompound().orElseThrow();
                String title=switch(key){
                    case "journal" -> "Journal "+t.getLongOr("epochMillis",0);
                    case "nextSession" -> text(t,"label");
                    default -> text(t,"name");
                };
                Kind kind=switch(key){
                    case "journal","scenarios" -> Kind.JOURNAL;
                    case "nextSession" -> Kind.TASK;
                    default -> Kind.BOOKMARK;
                };
                add(next++,kind,title,text(t,key.equals("journal")?"text":"notes"),t,0,0);
            }
        if(!text(data,"sessionNote").isBlank())add(next++,Kind.JOURNAL,"Session note",text(data,"sessionNote"),data,0,0);
    }
    private void library(CompoundTag data)throws IOException{
        if(data.getIntOr("schema",1)>3)throw new IOException("Newer plan library");
        for(String key:List.of("bookmarks","viewpoints","terrainAssets"))for(var entry:data.getListOrEmpty(key)){
            var t=entry.asCompound().orElseThrow();
            add(next++,key.equals("terrainAssets")?Kind.JOURNAL:Kind.BOOKMARK,text(t,"name"),text(t,"notes"),t,0,0);
        }
    }
    private void routes(CompoundTag data)throws IOException{
        var rows=data.getListOrEmpty("routes");
        if(!rows.isEmpty()&&rows.getFirst() instanceof StringTag){
            var store=net.oceancanvas.mod.project.OceanCanvasAtlasRouteData.TYPE.codec().parse(NbtOps.INSTANCE,data).getOrThrow();
            var routes=store.routes();
            if(routes.size()!=rows.size())throw new IOException("Invalid packed Atlas routes");
            int i=0;
            for(var route:routes){
                String stops=rows.get(i++).asString().orElseThrow().split("\t",-1)[3];
                if(!stops.isBlank()&&stops.split(";",-1).length!=route.stops().size())
                    throw new IOException("Incomplete packed Atlas stops");
                for(var stop:route.stops()){
                    CompoundTag point=new CompoundTag();
                    point.putInt("x",stop.x());point.putInt("z",stop.z());
                    add(next++,Kind.BOOKMARK,route.name()+" / "+stop.title(),route.description(),point,0,0);
                }
            }
            return;
        }
        for(var entry:data.getListOrEmpty("routes")){
            var route=entry.asCompound().orElseThrow();
            for(var row:route.getListOrEmpty("stops")){
                var t=row.asCompound().orElseThrow();
                add(next++,Kind.BOOKMARK,text(route,"name")+" / "+text(t,"title"),text(route,"description"),t,0,0);
            }
        }
    }
    static String run(Path root,String[] args)throws Exception{
        Path dir=root.getParent(),file=dir.resolve("projects-v1.json");
        Path source=dir.getParent().resolve("dimensions/minecraft/overworld/data/oceancanvas");
        var session=NativeCanvas.session();
        var area=NativeCanvas.geometry();
        String grid=session.protection.grid(area,session.vanilla),zones=session.protection.zones(area);
        var book=Files.exists(file)?Projects.load(file):new Book(1,0,1,List.of(new Frame("Start",0,List.of(),0,grid,zones)));
        if(args.length>=3&&args[1].equals("task")){
            int id=Integer.parseInt(args[2]);
            var head=book.history().getFirst();
            var items=new ArrayList<>(head.items());
            var item=items.stream().filter(i->i.id()==id&&i.info()!=null).findFirst().orElseThrow(()->new IOException("No migrated task details"));
            var info=item.info();
            if(args.length==3)return "Task "+id+" parent="+info.parentTask()+" phase="+info.phase()+" plan="+info.plan()+
                " region="+info.region()+" priority="+info.priority()+" weight="+info.weight()+" checks="+info.checks().size();
            int index=Integer.parseInt(args[3])-1;
            var checks=new ArrayList<>(info.checks());
            var check=checks.get(index);
            if(args.length==4)return check.text()+" complete="+check.complete();
            if(!Set.of("done","open").contains(args[4]))throw new IOException("Expected done or open");
            checks.set(index,new Check(check.id(),check.text(),args[4].equals("done")));
            items.set(items.indexOf(item),item.details(new TaskInfo(info.parentTask(),info.priority(),info.weight(),info.phase(),info.plan(),info.region(),checks)));
            Projects.validate(items);
            String token=UUID.nameUUIDFromBytes((book.sequence()+Projects.JSON.toJson(items)).getBytes(UTF_8)).toString();
            if(args.length==5)return "Update "+check.text()+". Confirm "+token;
            if(args.length!=6||!args[5].equals(token))throw new IOException("Stale checklist");
            var history=new ArrayList<>(book.history());
            history.addFirst(new Frame("Checklist "+id,System.currentTimeMillis(),items,head.active(),grid,zones));
            if(history.size()>32)history.removeLast();
            Projects.store(file,new Book(1,book.sequence()+1,book.next(),history));
            return "Checklist saved";
        }
        if(args.length>1&&args[1].equals("links"))return links(root,file,book,args,grid,zones);
        if(book.history().stream().anyMatch(f->f.event().startsWith("Workspace upgrade "))||Files.exists(root.resolve("workspace.done")))
            return "Workspace already imported";
        var upgrade=new WorkspaceUpgrade(book);
        var digest=MessageDigest.getInstance("SHA-256");
        digest.update(session.completedIdentity());
        var files=new LinkedHashMap<String,byte[]>();
        long total=0;
        for(String name:SOURCES){
            var path=LegacyRecords.source(root,source,name);
            if(Files.notExists(path))continue;
            if(!Files.isRegularFile(path,LinkOption.NOFOLLOW_LINKS)||(total+=Files.size(path))>64000000)throw new IOException("Unsafe archive size");
            byte[] bytes=Files.readAllBytes(path);
            files.put(name+".dat",bytes);
            digest.update(name.getBytes(UTF_8));digest.update(bytes);
            if(name.equals("workspace_data")||name.equals("plan_library")||name.equals("atlas_routes")){
                var data=NbtIo.readCompressed(new ByteArrayInputStream(bytes),NbtAccounter.create(64000000)).getCompound("data").orElseThrow();
                if(name.equals("workspace_data"))upgrade.workspace(data);
                else if(name.equals("plan_library"))upgrade.library(data);
                else upgrade.routes(data);
            }
        }
        if(files.isEmpty())throw new IOException("No legacy workspace stores");
        Projects.validate(upgrade.items);
        int count=upgrade.next-book.next();
        if(Files.exists(file))files.put("projects-v1.json",Files.readAllBytes(file));
        String token=HexFormat.of().formatHex(digest.digest(PlanChannel.JSON.toJson(book).getBytes(UTF_8))).substring(0,32);
        if(args.length==1)return "Workspace import "+count+" items. Confirm "+token;
        if(args.length!=2||!token.equals(args[1]))throw new IOException("Stale workspace");
        files.put("id-map.json",PlanChannel.JSON.toJson(upgrade.ids).getBytes(UTF_8));
        var archive=root.resolve("workspace-"+UUID.randomUUID()+".zip");
        try(var out=new ZipOutputStream(Files.newOutputStream(archive,StandardOpenOption.CREATE_NEW))){
            for(var e:files.entrySet()){
                out.putNextEntry(new ZipEntry(e.getKey()));out.write(e.getValue());out.closeEntry();
            }
        }
        var history=new ArrayList<>(book.history());
        history.addFirst(new Frame("Workspace upgrade "+token,System.currentTimeMillis(),upgrade.items,upgrade.active,grid,zones));
        if(history.size()>32)history.removeLast();
        Projects.store(file,new Book(1,book.sequence()+1,upgrade.next,history));
        Expansion.publish(root.resolve("workspace.done"),archive.getFileName().toString().getBytes(UTF_8));
        return "Imported workspace "+count;
    }

    /** Replay just the archived task links for projects imported by V1.10-12. */
    private static String links(Path root,Path file,Book book,String[] args,String grid,String zones)throws Exception{
        String name=Files.readString(root.resolve("workspace.done")).strip();
        if(!name.matches("workspace-[a-f0-9-]{36}[.]zip"))throw new IOException("Unknown workspace archive");
        Path archive=root.resolve(name);
        if(!Files.isRegularFile(archive,LinkOption.NOFOLLOW_LINKS))throw new IOException("Missing workspace archive");
        var upgrade=new WorkspaceUpgrade(book);
        CompoundTag data;
        try(var zip=new ZipFile(archive.toFile())){
            var map=zip.getEntry("id-map.json");
            var source=zip.getEntry("workspace_data.dat");
            if(source==null||map==null||map.getSize()>64000000||map.getSize()<0)throw new IOException("Missing historical task map");
            try(var reader=new InputStreamReader(zip.getInputStream(map),UTF_8)){
                var entries=PlanChannel.JSON.fromJson(reader,com.google.gson.JsonObject.class);
                entries.entrySet().forEach(e->upgrade.ids.put(e.getKey(),e.getValue().getAsInt()));
            }
            try(var in=zip.getInputStream(source)){
                data=NbtIo.readCompressed(in,NbtAccounter.create(128000000)).getCompound("data").orElseThrow();
            }
        }
        var positions=new HashMap<Integer,Integer>();
        for(int i=0;i<upgrade.items.size();i++)if(upgrade.items.get(i).kind()==Kind.TASK)
            positions.put(upgrade.items.get(i).id(),i);
        int added=0;
        for(var entry:data.getListOrEmpty("projects")){
            var project=entry.asCompound().orElseThrow();
            var detail=progress(project);
            if(detail==null)continue;
            int key=upgrade.ref("projects",text(project,"id"));
            var item=upgrade.items.stream().filter(i->i.kind()==Kind.PROJECT&&i.id()==key).findFirst()
                .orElseThrow(()->new IOException("Historical project is missing"));
            if(item.info()==null){
                upgrade.items.set(upgrade.items.indexOf(item),item.details(detail));added++;
            }
        }
        for(var entry:data.getListOrEmpty("tasks")){
            var task=entry.asCompound().orElseThrow();
            var deps=task.getListOrEmpty("dependencies");
            TaskInfo details=upgrade.details(task);
            if(deps.size()<2&&details==null)continue;
            Integer pos=positions.get(upgrade.ref("tasks",text(task,"id")));
            if(pos==null)throw new IOException("Historical task is missing");
            var item=upgrade.items.get(pos);
            if(item.info()!=null)details=item.info();
            else if(details!=null)added++;
            var links=new LinkedHashSet<>(item.requirements());
            for(var dep:deps){
                int id=upgrade.ref("tasks",dep.asString().orElseThrow());
                if(!positions.containsKey(id))throw new IOException("Missing task dependency");
                if(links.add(id))added++;
            }
            upgrade.items.set(pos,new Item(item.id(),item.kind(),item.title(),item.note(),item.x(),item.y(),item.z(),
                item.parent(),links.isEmpty()?0:links.removeFirst(),item.stage(),List.copyOf(links),details,item.dimension()));
        }
        if(added==0)return "No missing workspace links";
        Projects.validate(upgrade.items);
        var digest=MessageDigest.getInstance("SHA-256");
        digest.update(PlanChannel.JSON.toJson(book).getBytes(UTF_8));
        String token=HexFormat.of().formatHex(digest.digest(PlanChannel.JSON.toJson(upgrade.items).getBytes(UTF_8))).substring(0,32);
        if(args.length==2)return "Restore "+added+" workspace links. Confirm "+token;
        if(args.length!=3||!args[2].equals(token))throw new IOException("Stale links");
        var history=new ArrayList<>(book.history());
        history.addFirst(new Frame("Workspace links "+token,System.currentTimeMillis(),upgrade.items,upgrade.active,grid,zones));
        if(history.size()>32)history.removeLast();
        Projects.store(file,new Book(1,book.sequence()+1,book.next(),history));
        return "Restored workspace links "+added;
    }
}
