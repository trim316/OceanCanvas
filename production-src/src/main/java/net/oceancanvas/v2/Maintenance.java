package net.oceancanvas.v2;

import java.nio.file.*;
import java.util.*;
import java.io.IOException;
import net.minecraft.server.MinecraftServer;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.storage.LevelResource;
import net.fabricmc.fabric.api.event.lifecycle.v1.*;
import static java.nio.file.StandardCopyOption.*;

/** One file per independent schedule. Due work is replayable after a crash. */
final class Maintenance {
    record Task(String name,long due,long period,String action){}
    private static final Set<String> ACTIONS=Set.of("health","save","both","deep");
    private static Task running;
    private static String surveyKey;
    private static long next;
    static Path folder(MinecraftServer s)throws IOException{
        return Files.createDirectories(s.getWorldPath(LevelResource.ROOT).resolve("oceancanvas-native/maintenance"));
    }
    static void save(Path root,Task task)throws IOException{
        Path tmp=Files.createTempFile(root,"schedule-",".tmp");
        Files.writeString(tmp,PlanChannel.JSON.toJson(task));
        Files.move(tmp,root.resolve(task.name+".job"),ATOMIC_MOVE,REPLACE_EXISTING);
    }
    static List<Task> jobs(Path root)throws IOException{
        List<Task> tasks=new ArrayList<>();
        try(var files=Files.newDirectoryStream(root,"*.job")){
            for(Path p:files){
                var t=PlanChannel.JSON.fromJson(Files.readString(p),Task.class);
                if(!t.name.matches("[a-zA-Z0-9_-]{1,32}")||!p.equals(root.resolve(t.name+".job"))||
                    !ACTIONS.contains(t.action)||t.period<0||t.period>31536000000L)throw new IOException("Invalid job");
                tasks.add(t);
            }
        }
        tasks.sort(Comparator.comparingLong(Task::due));
        return tasks;
    }
    static boolean ownsScan(){return running!=null&&!running.action.equals("save");}
    static void register(){
        SavedAtlas.register();
        ServerLifecycleEvents.SERVER_STARTING.register(RecoveryTransaction::startup);
        ServerLifecycleEvents.SERVER_STOPPED.register(s->{running=null;next=0;});
        ServerTickEvents.END_SERVER_TICK.register(s->{
            long now=System.currentTimeMillis();
            if(now<next)return;
            next=now+1000;
            try{
                if(!NativeCanvas.session().status().startsWith("COMPLETE"))return;
                Path root=folder(s);
                var health=WorldHealth.get();
                if(running==null){
                    var jobs=jobs(root);
                    if(jobs.isEmpty()||jobs.getFirst().due>now||health.scanning())return;
                    var t=jobs.getFirst();
                    var identity=NativeCanvas.session().completedIdentity();
                    if(t.action.equals("deep")){
                        RecoveryTransaction.check(root);
                        if(!health.writable(s.createCommandSourceStack()))throw new IOException("Storage unavailable");
                    }
                    if(!t.action.equals("health")&&!s.saveEverything(true,true,true))throw new IOException("Save refused");
                    if(t.action.equals("deep")){
                        surveyKey=SurveyCheckpoint.identity(root,t,identity,NativeCanvas.geometry());
                        var result=health.beginStored(s.createCommandSourceStack(),true,null);
                        if(!result.equals("Stored scan queued"))throw new IOException(result);
                        running=t;
                        health.resumeScheduled(root.resolve(t.name+".survey"),surveyKey);
                        return;
                    }
                    running=t;
                    if(!t.action.equals("save")){health.schedule();return;}
                }
                if(health.scanning()){
                    if(running.action.equals("deep"))health.checkpointScheduled(root.resolve(running.name+".survey"),surveyKey);
                    return;
                }
                Task t=running;
                String result=t.action.equals("save")?"saved":t.action.equals("deep")?health.surveyReport():health.outcome();
                if(t.action.equals("deep")){
                    String report=java.time.Instant.ofEpochMilli(now)+" "+result;
                    var tmp=Files.createTempFile(root,"report-",".tmp");
                    try{
                        Files.writeString(tmp,report);
                        RecoveryTransaction.sync(tmp);
                        Files.move(tmp,root.resolve(t.name+".report"),ATOMIC_MOVE,REPLACE_EXISTING);
                    }finally{Files.deleteIfExists(tmp);}
                    org.slf4j.LoggerFactory.getLogger("OceanCanvas").info("OC deep report {} {}",t.name,report);
                }
                Files.writeString(root.resolve(t.name+".log"),now+" "+t.action+" "+result+"\n",
                    StandardOpenOption.CREATE,StandardOpenOption.APPEND);
                if(t.period==0)Files.delete(root.resolve(t.name+".job"));
                else save(root,new Task(t.name,now+t.period,t.period,t.action));
                running=null;
                if(t.action.equals("deep"))Files.deleteIfExists(root.resolve(t.name+".survey"));
            }catch(IllegalStateException unavailable){next=now+10000;}
            catch(Exception failure){next=now+60000;org.slf4j.LoggerFactory.getLogger("OceanCanvas").error("Maintenance stalled",failure);}
        });
    }
    private static String overnight(CommandSourceStack src,Path root,String[] args)throws IOException{
        if(args.length!=2 || src.getLevel()!=src.getServer().overworld())
            throw new IOException("Use overnight queue, status or cancel in the Overworld");
        var tasks=jobs(root);
        var task=tasks.stream().filter(t->t.name.equalsIgnoreCase("overnight")).findFirst().orElse(null);
        if(task!=null && (!task.name.equals("overnight")||!task.action.equals("deep")||task.period!=0))
            throw new IOException("Name reserved by an existing schedule");
        return switch(args[1]){
            case "queue" -> {
                if(task!=null)yield "Overnight already queued";
                if(tasks.size()>=64 || !WorldHealth.get().writable(src))throw new IOException("Check storage and queue");
                save(root,new Task("overnight",System.currentTimeMillis(),0,"deep"));
                yield "Overnight queued. Keep the server running.";
            }
            case "status" -> {
                if(task!=null){
                    if(task.equals(running))yield "Overnight "+WorldHealth.get().outcome();
                    yield "Overnight waiting. "+NativeCanvas.session().status().split(" ")[0];
                }
                var report=root.resolve("overnight.report");
                if(Files.notExists(report,LinkOption.NOFOLLOW_LINKS))yield "No overnight report";
                if(!Files.isRegularFile(report,LinkOption.NOFOLLOW_LINKS)||Files.size(report)>1024)
                    throw new IOException("Invalid overnight report");
                yield Files.readString(report);
            }
            case "cancel" -> {
                if(task==null)yield "Nothing queued";
                if(task.equals(running))throw new IOException("Task active");
                Files.delete(root.resolve("overnight.job"));
                Files.deleteIfExists(root.resolve("overnight.survey"));
                yield "Overnight cancelled";
            }
            default -> throw new IOException("Use overnight queue, status or cancel");
        };
    }

    static int command(CommandSourceStack src,String text){
        try{
            String[] a=text.trim().split("\\s+");
            var s=src.getServer();
            var session=NativeCanvas.session();
            StudioCanvas dimension=session.secondary;
            if(a[0].equals("dimension")){
                if(a.length<2)throw new IOException("dimension NAME [action]");
                dimension=session.dimensions.get("oceancanvas:canvas_"+a[1]);
                if(dimension==null)throw new IOException("Unknown dimension");
                a=Arrays.copyOfRange(a,1,a.length);
                a[0]="studio";
            }
            if(!a[0].equals("studio")&&!a[0].equals("overnight"))session.completedIdentity();
            Path root=folder(s);
            RecoveryTransaction.check(root);
            String message;
            if(a[0].equals("overnight")){
                message=overnight(src,root,a);
                if(src.getPlayer()!=null)ManagerNetwork.reply(src,false,message.substring(0,Math.min(256,message.length())),true);
            }else if(a[0].equals("studio")){
                if(a.length>1&&a[1].equals("migrate")){
                    session.completedIdentity();
                    dimension.identity();
                    message=LegacyPlan.run(s,root,Arrays.copyOfRange(a,1,a.length),dimension);
                }else if(a.length>1&&Set.of("atlas","catalog").contains(a[1])){
                    session.completedIdentity();
                    dimension.identity();
                    message=FeatureCatalog.run(s,root,Arrays.copyOfRange(a,1,a.length),dimension);
                }else if(a.length>1&&a[1].equals("entities"))
                    message=LivingRecovery.entities(s,Arrays.copyOfRange(a,1,a.length),dimension);
                else if(a.length>1&&(a[1].equals("recover")||a[1].equals("transfer")))
                    message=TerrainTransfer.run(src,root,Arrays.copyOfRange(a,1,a.length),dimension);
                else message=dimension.command(s,a);
            }
            else if(Set.of("policy","explain","zone").contains(a[0]))message=session.protection.regionCommand(NativeCanvas.geometry(),a);
            else if(a[0].equals("create"))message=CanvasPacks.create(root.getParent().getParent(),a);
            else if(a[0].equals("dimensions"))message=String.join(", ",new TreeSet<>(session.dimensions.keySet()));
            else if(a[0].equals("safeguards")){
                if(src.getLevel()!=s.overworld() || !WorldHealth.get().writable(src))
                    throw new IOException("Completed writable Overworld required");
                message=LegacySafeguards.run(root,a,src);
                if(message.isEmpty())return 1;
                if(src.getPlayer()!=null)ManagerNetwork.reply(src,false,message,true);
            }
            else if(a[0].equals("records"))message=LegacyRecords.run(s.overworld(),root,a);
            else if(a[0].equals("inventory"))message=LivingRecovery.inventory(s,a);
            else if(a[0].equals("entities"))message=LivingRecovery.entities(s,a);
            else if(a[0].equals("workspace"))message=WorkspaceUpgrade.run(root,a);
            else if(a[0].equals("catalog")||a[0].equals("atlas"))message=FeatureCatalog.run(s,root,a);
            else if(a[0].equals("stores"))message=LegacyStores.run(s,root,a);
            else if(a[0].equals("transfer")||a[0].equals("recover"))message=TerrainTransfer.run(src,root,a);
            else if(a[0].equals("live"))message=LivePatch.run(src,root,a);
            else if(a[0].equals("migrate"))message=LegacyPlan.run(s,root,a);
            else if(a[0].equals("list"))message=jobs(root).toString();
            else{
                if(!a[1].matches("[a-zA-Z0-9_-]{1,32}"))throw new IllegalArgumentException();
                Path file=root.resolve(a[1]+".job");
                if(a[0].equals("cancel")&&a.length==2){
                    if(running!=null&&running.name.equals(a[1]))throw new IOException("Task active");
                    Files.delete(file);Files.deleteIfExists(root.resolve(a[1]+".survey"));message="Cancelled "+a[1];
                }else{
                    if(a.length!=5||!a[0].equals("add")||!ACTIONS.contains(a[4])||
                        Files.exists(file)||jobs(root).size()>=64)throw new IllegalArgumentException();
                    long delay=Long.parseLong(a[2]),repeat=Long.parseLong(a[3]);
                    if(delay<0||delay>525600||repeat<0||repeat>525600)throw new IllegalArgumentException();
                    save(root,new Task(a[1],System.currentTimeMillis()+delay*60000,repeat*60000,a[4]));
                    message="Scheduled "+a[1];
                }
            }
            if(a[0].equals("studio")&&src.getPlayer()!=null)ManagerNetwork.reply(src,false,
                message.substring(0,Math.min(256,message.length())),true);
            src.sendSuccess(()->Component.literal(message),false);
            return 1;
        }catch(Exception failure){
            String error="Maintenance refused "+failure.getMessage();
            if((text.startsWith("overnight")||text.startsWith("studio")||text.startsWith("safeguards"))&&src.getPlayer()!=null)
                ManagerNetwork.reply(src,false,error.substring(0,Math.min(256,error.length())),false);
            src.sendFailure(Component.literal(error));
            return 0;
        }
    }
}
