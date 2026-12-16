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
                    check(lines>0 && tiles>0,"Blueprint extraction");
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
                    case 6 -> {click(s,a,132);input.setValue("65");click(s,b,150);click(s,a,184);step++;}
                    case 7 -> {
                        check(sheet.paths().size()==1 && sheet.paths().getFirst().points().size()==4 &&
                            sheet.paths().getFirst().guideData().equals("SMOOTH") && sheet.paths().getFirst().elevationProfile().size()==1,"trace");
                        ClientPlayNetworking.send(new Request("dropPath",revision,"{}"));step++;
                    }
                    case 8 -> {if(msg.startsWith("Stale")){click(s,400,10);step=80;}}
                    case 80 -> {
                        check((int)get(s,"tab")==5,"Tools");
                        input.setValue("2 7");click(s,b,114);
                        input.setValue("62 70");click(s,a,132);
                        click(s,b,168);step++;
                    }
                    case 81 -> {
                        check(sheet.paths().getFirst().guideData().contains("VARWIDTH=2,7"),"taper");
                        click(s,120,11);step++;
                    }
                    case 82 -> {
                        input.setValue("2 0");click(s,a,132);click(s,a,185);step++;
                    }
                    case 83 -> {
                        check(msg.equals("Saved"),"shape");
                        click(s,195,10);step=9;
                    }
                    case 9 -> {input.setValue("chart.png");click(s,a,78);step++;}
                    case 10 -> {
                        if((boolean)get(s,"importing"))return;
                        check((int)get(s,"tileCount")>0,"tile upload");click(s,a,132);step++;
                    }
                    case 11 -> {click(s,62,57);step++;}
                    case 12 -> {click(s,135,130);step++;}
                    case 13 -> {click(s,272,267);step++;}
                    case 14 -> {click(s,199,194);step=140;}
                    case 140 -> {click(s,b,132);step=15;}
                    case 15 -> {input.setValue("-75 -75 75 75");click(s,a,203);click(s,a,184);step++;}
                    case 16 -> {
                        if((boolean)get(s,"importing"))return;
                        check(sheet.images().size()==1 && sheet.images().getFirst().registrationPoints().size()==2,"registration");
                        check((int)get(s,"tileCount")>0,"tile render");
                        Screenshot.grab(mc,true);click(s,348,11);step++;
                    }
                    case 17 -> {click(s,a,78);click(s,a,150);step++;}
                    case 18 -> {Screenshot.grab(mc,true);click(s,275,11);step++;}
                    case 19 -> {click(s,a,184);step++;}
                }
            }catch(Exception e){throw new RuntimeException(e);}
        });
    }
}