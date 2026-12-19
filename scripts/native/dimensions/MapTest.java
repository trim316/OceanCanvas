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
                if(!(screen instanceof NativeManagerScreen s))return;
                if(!((ManagerNetwork)get(s,"data")).operator())return;
                int page=(int)get(s,"page");
                String note=(String)get(s,"note");
                String token=(String)get(s,"studioToken");
                System.out.println("STUDIO UI step="+step+" page="+page+" "+note.split("Confirm ")[0]);
                switch(step){
                    case 1 -> {click(s,s.width-100,195);step++;}
                    case 2 -> {check(page==2,"generation");click(s,s.width-100,145);step++;}
                    case 3 -> {
                        check(page==7,"studio");
                        if(!note.contains("Studio COMPLETE"))return;
                        ((EditBox)get(s,"studioInput")).setValue("0 0");
                        click(s,s.width/2,118);step++;
                    }
                    case 4 -> {if(token.isEmpty())return;click(s,33,157);step++;}
                    case 5 -> {if(!note.contains("locks=2"))return;click(s,s.width-90,10);step++;}
                    case 6 -> {check(page==2,"back");System.out.println("STUDIO UI PASS");mc.stop();}
                }
            }catch(Exception e){throw new RuntimeException(e);}
        });
    }
}
