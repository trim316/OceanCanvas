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
                var screen=mc.gui.screen();
                if(step==0){mc.getConnection().sendCommand("oceancanvas manager");step++;return;}
                if(step==1 && screen instanceof NativeManagerScreen s){click(s,120,9);step++;return;}
                if(!(screen instanceof PlanningScreen s) || (boolean)get(s,"waiting"))return;
                var sheet=(Sheet)get(s,"sheet");
                String msg=get(s,"message").toString();
                boolean edit=(boolean)get(s,"writable");
                var input=(EditBox)get(s,"input");
                int a=s.width-120,b=s.width-48;
                System.out.println("PLAN step="+step+" op="+edit+" paths="+sheet.paths().size()+" refs="+sheet.images().size()+" "+msg);
                if(!edit)return;
                if(step==2){
                    int[] grid={8,8,8,8,8, 8,1,1,1,8, 8,1,0,1,4, 8,1,1,1,8, 8,8,8,8,8};
                    var flood=TerrainStudy.flood(grid,5);
                    check(flood.depth()[12]==4&&flood.flow().outlet()[12]==14,"spill routing");
                    System.out.println("SPILL PASS");
                    ClientPlayNetworking.send(new Request("path",get(s,"revision").toString(),PlanChannel.JSON.toJson(box("Inner",4,12))));
                    step++;return;
                }
                if(step==3){
                    if(sheet.paths().size()!=1)return;
                    set(s,"vector",box("Outer",0,16));
                    set(s,"combine",2);
                    input.setValue("Inner");
                    var method=s.getClass().getDeclaredMethod("combinePolygon");
                    method.setAccessible(true);method.invoke(s);method.invoke(s);
                    step++;return;
                }
                if(step==4){
                    if(sheet.paths().size()<2)return;
                    double sum=0;
                    for(var v:sheet.paths())if(v.name().startsWith("Outer")){
                        var poly=new java.awt.Polygon();
                        for(var p:v.points())poly.addPoint(p.x(),p.z());
                        check(!poly.contains(8,8),"hole");
                        sum+=net.oceancanvas.mod.planning.OceanCanvasGeometry.area(v.points());
                    }
                    check(Math.abs(sum-192)<0.01,"area "+sum);
                    System.out.println("HOLE PASS area="+sum);
                }
                if(step<=6){set(s,"analysis",step+6);step++;return;}
                System.out.println("PLAN PASS");mc.stop();
            }catch(Exception e){throw new RuntimeException(e);}
        });
    }
    void set(Object o,String name,Object value)throws Exception{
        var f=o.getClass().getDeclaredField(name);f.setAccessible(true);f.set(o,value);
    }
    PlanningObject box(String name,int a,int b){
        return new PlanningObject("v_"+java.util.UUID.randomUUID().toString().replace("-",""),"FREEFORM_AREA",name,
            List.of(new Point(a,a),new Point(b,a),new Point(b,b),new Point(a,b)),true,false,0,"","","",0xffaabbcc,0x3070cab0,3,List.of(),"",false);
    }
}
