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

public class MapTest implements ClientModInitializer {
    double difference;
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
                var screen=mc.gui.screen();
                if(step==0){mc.getConnection().sendCommand("oceancanvas manager");step++;return;}
                if(step==1 && screen instanceof NativeManagerScreen s){click(s,120,9);step++;return;}
                if(step==20 && screen==null){
                    if(++frames<9)return;
                    check(mc.player.getY()>150,"camera above Blueprint");
                    var f=OceanCanvasBlueprintOverlay.class.getDeclaredField("frameState");f.setAccessible(true);
                    var state=f.get(null);
                    int lines=((java.util.List<?>)get(state,"segments")).size();
                    int tiles=((java.util.List<?>)get(state,"referenceTiles")).size();
                    System.out.println("PLAN world lines="+lines+" tiles="+tiles);
                    int faces=0;
                    for(var segment:(java.util.List<?>)get(state,"segments"))if(get(segment,"face")!=null)faces++;
                    System.out.println("SOLID faces="+faces);
                    check(faces>=6,"Solid extraction");
                    Screenshot.grab(mc,true);step++;return;
                }
                if(step==21){System.out.println("PLAN PASS "+(reload?"restart":"edit"));mc.stop();return;}
                if(!(screen instanceof PlanningScreen s) || (boolean)get(s,"waiting"))return;
                var sheet=(Sheet)get(s,"sheet");
                String msg=get(s,"message").toString();
                boolean edit=(boolean)get(s,"writable");
                var input=(EditBox)get(s,"input");
                int a=s.width-120,b=s.width-48;
                System.out.println("PLAN step="+step+" op="+edit+" paths="+sheet.paths().size()+" refs="+sheet.images().size()+" "+msg);
                switch(step){
                    case 2 -> {
                        revision=(String)get(s,"revision");
                        if(!sheet.paths().isEmpty()){
                            reload=true;
                            check(!edit && sheet.paths().getFirst().name().equals("Tideway") && sheet.images().getFirst().registrationPoints().size()==2,"reload");
                            check((int)get(s,"tileCount")==0,"expected missing image");
                            s.onFilesDrop(java.util.List.of(mc.gameDirectory.toPath().resolve("oceancanvas/imports/chart.png")));
                            step=16;return;
                        }
                        check(!edit,"non-op expected");
                        ClientPlayNetworking.send(new Request("path",revision,"{}"));step++;
                    }
                    case 3 -> {if(msg.startsWith("Operator")){click(s,a,203);step++;}}
                    case 4 -> {if(!edit){click(s,a,203);return;}click(s,a,78);step++;}
                    case 5 -> {
                        click(s,144,180);click(s,153,140);click(s,184,150);click(s,193,181);
                        input.setValue("Tideway");click(s,b,96);step++;
                    }
                    case 6 -> {
                        var update=s.getClass().getDeclaredMethod("update",String.class,Object.class);
                        update.setAccessible(true);update.invoke(s,"type","ISLAND");
                        var tab=s.getClass().getDeclaredField("tab");tab.setAccessible(true);tab.setInt(s,5);
                        step++;
                    }
                    case 7 -> {input.setValue("65 96");click(s,a,132);click(s,b,168);step++;}
                    case 8 -> {
                        check(sheet.paths().size()==1 && sheet.paths().getFirst().guideData().contains("CLIFF_Y"),"stored solid");
                        var tab=s.getClass().getDeclaredField("tab");tab.setAccessible(true);tab.setInt(s,4);
                        step=9;
                    }
                    case 9 -> {click(s,b,203);step++;}
                    case 10 -> {
                        check((int)get(s,"tab")==7,"Scale lab");
                        input.setValue("150");click(s,a,78);
                        input.setValue("24");click(s,a,96);step++;
                    }
                    case 11 -> {click(s,b,132);step++;}
                    case 12 -> {
                        var v=(net.oceancanvas.mod.project.OceanCanvasPlanningData.PlanningObject)get(s,"vector");
                        var p=v.points();var q=sheet.paths().getFirst().points();
                        check(p.size()==4 && Math.abs((p.get(1).z()-p.getFirst().z())-1.5*(q.get(1).z()-q.getFirst().z()))<=1,"applied scale");
                        System.out.println("APPLY SCALE PASS");
                        var method=s.getClass().getDeclaredMethod("points",java.util.List.class);
                        method.setAccessible(true);
                        method.invoke(s,java.util.List.of(p.get(0),p.get(2),p.get(1),p.get(3)));
                        var tab=s.getClass().getDeclaredField("tab");tab.setAccessible(true);tab.setInt(s,6);
                        step++;
                    }
                    case 13 -> {click(s,a,150);step++;}
                    case 14 -> {
                        check(msg.contains("1 crossings"),"crossing detected");
                        System.out.println("CROSSING PASS");Screenshot.grab(mc,true);step++;
                    }
                    case 15,17 -> {
                        var update=s.getClass().getDeclaredMethod("update",String.class,Object.class);
                        update.setAccessible(true);update.invoke(s,"id","v_00112233445566778899001122334455");
                        var method=s.getClass().getDeclaredMethod("points",java.util.List.class);
                        method.setAccessible(true);
                        method.invoke(s,sheet.paths().getFirst().points().stream().map(p->
                            new net.oceancanvas.mod.project.OceanCanvasPlanningData.Point(p.x()+20,p.z())).toList());
                        var combine=s.getClass().getDeclaredField("combine");combine.setAccessible(true);
                        combine.setInt(s,step==15?2:3);
                        input.setValue("Tideway");click(s,b,96);step++;
                    }
                    case 16,18 -> {
                        var v=(net.oceancanvas.mod.project.OceanCanvasPlanningData.PlanningObject)get(s,"vector");
                        int right=v.points().stream().mapToInt(p->p.x()).max().orElseThrow();
                        int left=v.points().stream().mapToInt(p->p.x()).min().orElseThrow();
                        double original=Math.abs(OceanCanvasGeometry.area(sheet.paths().getFirst().points()));
                        double area=Math.abs(OceanCanvasGeometry.area(v.points()));
                        System.out.println("AREA "+original+" "+area);
                        check(area>0&&area<original,"proper subset");
                        if(step==16)difference=area;
                        else check(Math.abs(difference+area-original)<original*.03,"partition after integer rounding");
                        System.out.println((step==16?"SUBTRACT":"INTERSECT")+" PASS "+left+".."+right);
                        step++;
                    }
                    case 19 -> {System.out.println("PLAN PASS geometry");mc.stop();}
                }
            }catch(Exception e){throw new RuntimeException(e);}
        });
    }
}