package test;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.input.*;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.Screenshot;
import net.oceancanvas.mod.gui.*;
import net.oceancanvas.mod.planning.*;
import net.oceancanvas.v2.PlanChannel.*;
import java.nio.file.Path;
import net.oceancanvas.v2.*;
import net.oceancanvas.mod.project.OceanCanvasPlanningData.*;
import java.util.List;

public class MapTest implements ClientModInitializer {
    int tick,step,frames;
    boolean reload;
    String revision;
    Object get(Object target,String name)throws Exception{
        var field=target.getClass().getDeclaredField(name);field.setAccessible(true);return field.get(target);
    }
    void click(Screen s,int x,int y){s.mouseClicked(new MouseButtonEvent(x,y,new MouseButtonInfo(0,0)),false);}
    void check(boolean ok,String msg){if(!ok)throw new AssertionError(msg);}
    public void onInitializeClient(){
        ClientTickEvents.END_CLIENT_TICK.register(mc->{
            if(++tick%15!=0)return;
            if(tick>1800){mc.stop();return;}
            if(mc.player==null||mc.getConnection()==null)return;
            try{
                if(java.nio.file.Files.exists(mc.gameDirectory.toPath().resolve("repair-test"))){
                    var original=mc.gameDirectory.toPath().resolve("oceancanvas/imports/chart.png");
                    var item=OceanCanvasReferenceAssetStore.importImage(original);
                    var cache=item.directory().resolve("source.png");
                    var backups=java.nio.file.Files.createTempDirectory(mc.gameDirectory.toPath(),"backups");
                    try(var out=new java.util.zip.ZipOutputStream(java.nio.file.Files.newOutputStream(backups.resolve("saved.oceanproject")))){
                        out.putNextEntry(new java.util.zip.ZipEntry("../redirect.png"));
                        out.write(new byte[]{1,2});
                        out.putNextEntry(new java.util.zip.ZipEntry("nested/renamed.png"));
                        java.nio.file.Files.copy(original,out);
                    }
                    var ids=java.util.Set.of(item.assetId());
                    java.nio.file.Files.writeString(cache,"damaged");
                    check(OceanCanvasReferenceAssetStore.recoverFolder(backups,ids)==1,"damaged");
                    check(java.nio.file.Files.mismatch(cache,original)==-1,"bytes");
                    check(!java.nio.file.Files.exists(backups.getParent().resolve("redirect.png")),"traversal");
                    java.nio.file.Files.delete(OceanCanvasReferenceAssetStore.tilePath(item.assetId(),0,0,0));
                    check(OceanCanvasReferenceAssetStore.recoverFolder(backups,ids)==1,"tile");
                    check(OceanCanvasReferenceAssetStore.recoverFolder(backups,ids)==0,"duplicate");
                    System.out.println("REPAIR PASS");mc.stop();return;
                }
                var screen=mc.gui.screen();
                var incoming=mc.gameDirectory.toPath().resolve("target.oceanproject");
                boolean merge=java.nio.file.Files.exists(incoming);
                boolean timeline=java.nio.file.Files.exists(mc.gameDirectory.toPath().resolve("timeline-test"));
                if(merge||step>=11){
                    if(!mc.level.dimension().identifier().toString().equals("oceancanvas:canvas_ruby"))return;
                    if(step==0||step==11){
                        var ctor=ProjectScreen.class.getDeclaredConstructor(Screen.class);
                        ctor.setAccessible(true);
                        mc.gui.setScreen(ctor.newInstance((Screen)null));step=12;return;
                    }
                    if(!(screen instanceof ProjectScreen ps)||(boolean)get(ps,"waiting")||(boolean)get(ps,"busy"))return;
                    var view=(Projects.View)get(ps,"view");
                    if(view==null)return;
                    check(view.bounds().equals("-64 -64 64 64"),"wrong bounds "+view.bounds());
                    int left=ps.width/2+4,right=ps.width*3/4+3;
                    String message=(String)get(ps,"message");
                    System.out.println("BUNDLE step="+step+" "+message);
                    switch(step){
                        case 12 -> {click(ps,246,9);step++;}
                        case 13 -> {if(merge)ps.onFilesDrop(List.of(incoming));else click(ps,right,timeline?206:150);step++;}
                        case 14 -> {
                            if(!merge){
                                check(message.contains(".oceanproject"),"package missing");
                                System.out.println("BUNDLE PASS export");mc.stop();return;
                            }
                            check(message.contains(timeline?"2 frames":"2 sheets"),"bad preview");
                            click(ps,left,185);step++;
                        }
                        case 15 -> {click(ps,left,185);step++;}
                        case 16 -> {
                            check(message.equals(timeline?"Timeline and gallery restored":"Saved")&&view.sheet().paths().size()==1,"merge failed");
                            ((EditBox)get(ps,"growth")).setValue("0 0 64 64");step++;
                        }
                        case 17 -> {click(ps,left,79);step++;}
                        case 18 -> {
                            check(view.forecast().split(" ")[3].equals("64"),"not Ruby");
                            Path file=mc.gameDirectory.toPath().resolve("expected-rate");
                            if(java.nio.file.Files.exists(file)){
                                var sample=java.nio.file.Files.readString(file).split(" ");
                                long rate=Math.max(1,Long.parseLong(sample[1])*1000000000L/Long.parseLong(sample[2]));
                                check(view.forecast().endsWith(" "+rate),"rate differs");
                                System.out.println("FORECAST PASS "+view.forecast());
                            }
                            click(ps,right,79);step++;
                        }
                        case 19 -> {click(ps,right,79);step++;}
                        case 20 -> {check(message.startsWith("Queued"),"queue failed");
                            System.out.println("BUNDLE PASS merge and Ruby expansion");mc.stop();}
                    }
                    return;
                }
                if(java.nio.file.Files.exists(mc.gameDirectory.toPath().resolve("plans-test"))){
                    String ruby="oceancanvas:canvas_ruby",cove="oceancanvas:canvas_cove";
                    String wanted=step<5||step>=10?ruby:cove;
                    if(!mc.level.dimension().identifier().toString().equals(wanted))return;
                    if(step==0||step==5){
                        if(step==5){
                            if(!NativePlans.matches(cove))return;
                            check(NativePlans.images().isEmpty()&&NativePlans.vectors().isEmpty(),"leaked Ruby plan");
                        }
                        var ctor=PlanningScreen.class.getDeclaredConstructor(Screen.class,int.class);
                        ctor.setAccessible(true);mc.gui.setScreen(ctor.newInstance(null,256));step++;return;
                    }
                    if(step==4||step==9||step==10){
                        if(!NativePlans.matches(wanted)||NativePlans.vectors().size()!=1)return;
                        check(NativePlans.vectors().getFirst().name().equals(wanted),"wrong layer");
                        var field=OceanCanvasBlueprintOverlay.class.getDeclaredField("frameState");field.setAccessible(true);
                        Object state=field.get(null);
                        int lines=((List<?>)get(state,"segments")).size(),tiles=((List<?>)get(state,"referenceTiles")).size();
                        if(lines==0||step!=9&&tiles==0)return;
                        if(step==9)check(tiles==0,"Ruby reference leaked");
                        System.out.println("PLANES "+wanted+" lines="+lines+" tiles="+tiles);
                        if(step==10){
                        System.out.println("PLANES PASS");
                        if(java.nio.file.Files.exists(mc.gameDirectory.toPath().resolve("bundle-test")))step++;
                        else mc.stop();
                        return;
                    }
                        mc.getConnection().sendCommand("execute in "+(step==4?cove:ruby)+" run tp @s 0 120 0 180 90");
                        step++;return;
                    }
                    if(!(screen instanceof PlanningScreen editor)||(boolean)get(editor,"waiting"))return;
                    var sheet=(Sheet)get(editor,"sheet");
                    if(!wanted.equals(sheet.dimension()))return;
                    String rev=(String)get(editor,"revision");
                    if(step==1||step==6){
                        check(sheet.paths().isEmpty()&&sheet.images().isEmpty(),"unexpected initial plan");
                        if(step==1)revision=rev;else check(!rev.equals(revision),"revision scope");
                        var path=new PlanningObject("v_00000000000000000000000000000001","ROAD",wanted,
                            List.of(new Point(-12,0),new Point(step==1?12:8,0)),true,false,0,"","","",0xffeacd34,0,3,List.of(),"",true);
                        ClientPlayNetworking.send(new Request("path",rev,PlanChannel.JSON.toJson(path)));step++;return;
                    }
                    if(sheet.paths().isEmpty())return;
                    if(step==2){
                        Path img=mc.gameDirectory.toPath().resolve("oceancanvas/imports/chart.png");
                        OceanCanvasReferenceAssetStore.importImage(img);
                        String hash=java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(java.nio.file.Files.readAllBytes(img)));
                        var layer=new ReferenceLayer("r_00000000000000000000000000000001","Ruby",hash,true,.6,false,-20,-20,20,20,0,0,List.of(),"");
                        ClientPlayNetworking.send(new Request("image",rev,PlanChannel.JSON.toJson(layer)));step++;return;
                    }
                    if(step==3&&sheet.images().isEmpty())return;
                    OceanCanvasBlueprintOverlay.setEnabled(true);mc.gui.setScreen(null);step=step==3?4:9;return;
                }
                if(java.nio.file.Files.exists(mc.gameDirectory.toPath().resolve("saved-atlas-test"))){
                    if(step==0){
                        if(Math.abs(mc.player.getY()-181)>3)return;
                        var ctor=ProjectScreen.class.getDeclaredConstructor(Screen.class);
                        ctor.setAccessible(true);
                        mc.gui.setScreen(ctor.newInstance((Screen)null));step++;return;
                    }
                    if(!(screen instanceof ProjectScreen ps)||(boolean)get(ps,"waiting")||
                        ((List<?>)get(ps,"buttons")).isEmpty())return;
                    var view=(Projects.View)get(ps,"view");
                    if(view==null || !(boolean)get(ps,"edit"))return;
                    int x=Math.min(ps.width-158,ps.height-52)+24;
                    if(step==1){click(ps,92,10);step++;return;}
                    check((int)get(ps,"tab")==1,"Atlas tab");
                    if(step==2){click(ps,x,165);step++;return;}
                    if(step==3){
                        if(((String)get(ps,"atlasToken")).isEmpty()){click(ps,x,181);return;}
                        check(view.frame().items().isEmpty(),"No premature bookmarks");
                        click(ps,x,165);step++;return;
                    }
                    check(view.frame().items().stream().anyMatch(i->i.note().startsWith("Natural minecraft:mineshaft")),"Saved mineshaft");
                    check(view.frame().items().stream().anyMatch(i->i.note().equals("Biome minecraft:ocean")),"Ocean pin");
                    System.out.println("SAVED ATLAS UI PASS "+get(ps,"message"));mc.stop();return;
                }
                if(java.nio.file.Files.exists(mc.gameDirectory.toPath().resolve("atlas-test"))){
                    String key="oceancanvas:canvas_ruby";
                    if(!mc.level.dimension().identifier().toString().equals(key))return;
                    if(step==0){
                        var ctor=ProjectScreen.class.getDeclaredConstructor(Screen.class);
                        ctor.setAccessible(true);
                        mc.gui.setScreen(ctor.newInstance((Screen)null));step++;return;
                    }
                    if(!(screen instanceof ProjectScreen projects))return;
                    var view=(Projects.View)get(projects,"view");
                    if(view==null)return;
                    check(key.equals(view.frame().dimension()),"wrong map");
                    if(step==1){
                        var tab=ProjectScreen.class.getDeclaredField("tab");tab.setAccessible(true);tab.setInt(projects,1);
                        step++;return;
                    }
                    var frame=view.frame();
                    var export=ProjectScreen.class.getDeclaredMethod("export",Projects.Frame.class,int.class,String[].class);
                    export.setAccessible(true);
                    export.invoke(projects,frame,(int)Math.sqrt(frame.grid().length()),frame.zones().split(",",-1));
                    System.out.println("ATLAS UI PASS "+frame.dimension()+" "+get(projects,"message"));
                    mc.stop();return;
                }
                if(step==0){mc.getConnection().sendCommand("oceancanvas manager");step++;return;}
                if(step>=7&&screen instanceof PlanningScreen plan){
                    Path folder=mc.gameDirectory.toPath().resolve("oceancanvas/imports");
                    String hash=java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(java.nio.file.Files.readAllBytes(folder.resolve("chart.png"))));
                    if(step==7){
                        if((boolean)get(plan,"waiting"))return;
                        var f=plan.getClass().getDeclaredField("image");f.setAccessible(true);
                        f.set(plan,new ReferenceLayer("r_00000000000000000000000000000001","Harbor",hash,true,.6,false,-20,-20,20,20,0,0,List.of(),""));
                        check(!OceanCanvasReferenceAssetStore.exists(hash),"unexpected image");
                        plan.onFilesDrop(List.of(folder));step++;return;
                    }
                    if((boolean)get(plan,"importing"))return;
                    check(OceanCanvasReferenceAssetStore.exists(hash),"image restoration");
                    System.out.println("MULTI UI PASS "+get(plan,"message"));mc.stop();return;
                }
                if(!(screen instanceof NativeManagerScreen s))return;
                if(!((ManagerNetwork)get(s,"data")).operator())return;
                int page=(int)get(s,"page");
                if(java.nio.file.Files.exists(mc.gameDirectory.toPath().resolve("overnight-test"))){
                    if(((List<?>)get(s,"hits")).isEmpty())return;
                    int x=s.width-100;
                    String result=(String)get(s,"note");
                    switch(step){
                        case 1 -> {click(s,x,195);step++;}
                        case 2 -> {check(page==2,"Generation");click(s,x,166);step++;}
                        case 3 -> {
                            check(page==9,"Overnight check");
                            if(!result.equals("No overnight report"))return;
                            click(s,x,111);step++;
                        }
                        case 4 -> {
                            if(!result.contains("Stored complete")){
                                click(s,x,132);return;
                            }
                            check(result.contains("issues=0 missing=0 columns=185856"),"Stored coverage");
                            System.out.println("OVERNIGHT UI PASS "+result);mc.stop();
                        }
                    }
                    return;
                }
                if(java.nio.file.Files.exists(mc.gameDirectory.toPath().resolve("guards-test"))){
                    if(((List<?>)get(s,"hits")).isEmpty())return;
                    int x=s.width-100;
                    switch(step){
                        case 1 -> {click(s,x,155);step++;}
                        case 2 -> {check(page==3,"Inspector");click(s,x,175);step++;}
                        case 3 -> {check(page==6,"Selection tools");click(s,x,55);step++;}
                        case 4 -> {check(page==8,"Legacy locks");click(s,x,131);step++;}
                        case 5 -> {
                            if(((String)get(s,"lockToken")).isEmpty())return;
                            check(((java.util.BitSet)get(s,"proposedLocks")).equals(java.util.BitSet.valueOf(new long[]{3})),"preview cells");
                            check(!((ManagerNetwork)get(s,"data")).grid().contains("L"),"preview cannot mutate");
                            click(s,x,151);step++;
                        }
                        case 6 -> {
                            if(!((String)get(s,"note")).startsWith("Added 2 historical chunk"))return;
                            check(((ManagerNetwork)get(s,"data")).grid().equals("PPEE"),"mapped locks");
                            System.out.println("GUARDS UI PASS PPEE");mc.stop();
                        }
                    }
                    return;
                }
                if(java.nio.file.Files.exists(mc.gameDirectory.toPath().resolve("stored-test"))){
                    boolean area=java.nio.file.Files.exists(mc.gameDirectory.toPath().resolve("area-test"));
                    if(((List<?>)get(s,"hits")).isEmpty())return;
                    if(step==1){
                        if(area){
                            var select=s.getClass().getDeclaredMethod("select",int.class,boolean.class,boolean.class);
                            select.setAccessible(true);
                            select.invoke(s,0,false,false);
                        }
                        click(s,s.width-100,6);
                        check((int)get(s,"page")==4,"Open World Health");
                        step++;return;
                    }
                    check(page==4,"World Health");
                    boolean deep=java.nio.file.Files.exists(mc.gameDirectory.toPath().resolve("deep-test"));
                    int mode=area?6:deep?5:4;
                    if(step<mode+2){click(s,s.width-100,110);step++;return;}
                    check((int)get(s,"scanMode")==mode,"stored mode");
                    if(step==mode+2){click(s,s.width-100,130);step++;return;}
                    var health=(String[])get(s,"health");
                    if(!health[3].equals("Stored complete"))return;
                    check(health[5].equals("0 flagged"),"stored flags");
                    if(area){
                        String[] counts=health[4].split(" ");
                        int checked=Integer.parseInt(counts[0]);
                        check(checked>0 && checked+Integer.parseInt(counts[3])==256,"clipped selection");
                        check(health[12].equals(checked*256+" columns"),"area coverage");
                    }else check(health[12].equals(deep?"185856 columns":"2904 columns"),"stored results");
                    System.out.println("STORED UI PASS "+health[4]+" "+health[12]);mc.stop();return;
                }
                String note=(String)get(s,"note");
                String token=(String)get(s,"studioToken");
                System.out.println("STUDIO UI step="+step+" page="+page+" "+note.split("Confirm ")[0]);
                switch(step){
                    case 1 -> {click(s,s.width-100,195);step++;}
                    case 2 -> {check(page==2,"generation");click(s,s.width-100,145);step++;}
                    case 3 -> {
                        check(page==7,"studio");
                        var name=(EditBox)get(s,"canvasName");
                        if(name.getValue().isEmpty()){
                            name.setValue("ruby");click(s,34,97);return;
                        }
                        if(!note.contains("canvas_ruby COMPLETE"))return;
                        ((EditBox)get(s,"studioInput")).setValue("0 0");
                        click(s,s.width/2,118);step++;
                    }
                    case 4 -> {if(token.isEmpty())return;click(s,33,157);step++;}
                    case 5 -> {if(!note.contains("locks=1"))return;click(s,s.width-90,10);step++;}
                    case 6 -> {check(page==2,"back");click(s,120,9);step++;}
                }
            }catch(Exception e){throw new RuntimeException(e);}
        });
    }
}
