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
import net.oceancanvas.v2.Projects.*;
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
                if(step==1 && screen instanceof NativeManagerScreen s){click(s,190,9);step++;return;}
                if(!(screen instanceof ProjectScreen s)||(boolean)get(s,"waiting"))return;
                View v=(View)get(s,"view");
                String msg=get(s,"message").toString();
                boolean edit=(boolean)get(s,"edit");
                var f=(EditBox[])get(s,"fields");
                int x=s.width/2+5, y=Math.min(s.width-158,s.height-52)+20;
                System.out.println("PROJECT step="+step+" op="+edit+" items="+v.frame().items().size()+" revision="+v.sequence()+" "+msg);
                switch(step){
                    case 2 -> {
                        check(!edit,"viewer");
                        if(v.sequence()>0){
                            check(v.frame().items().size()==2 && v.frame().active()==1,"restart");
                            check(v.frame().items().getLast().needs()==0,"task");
                            System.out.println("PROJECT PASS restart");mc.stop();return;
                        }
                        ClientPlayNetworking.send(new Request("snapshot","0","Denied"));step++;
                    }
                    case 3 -> {check(msg.startsWith("Operator"),"access");click(s,208,9);step++;}
                    case 4 -> {
                        if(!edit){click(s,208,9);return;}
                        f[0].setValue("Harbor & Coast");f[1].setValue("North breakwater");
                        f[2].setValue("-122 65 84");click(s,x,165);step++;
                    }
                    case 5 -> {check(v.sequence()==1,"project");click(s,x,182);step++;}
                    case 6 -> {
                        check(v.frame().active()==1,"focus");click(s,109,s.height-30);
                        f[0].setValue("Build pier");f[2].setValue("90 64 -82");
                        click(s,x,149);click(s,x,165);step++;
                    }
                    case 7 -> {
                        check(v.frame().items().getLast().kind()==Kind.TASK && v.frame().items().getLast().parent()==1,"task");
                        Screenshot.grab(mc,true);click(s,x,199);step++;
                    }
                    case 8 -> {check(v.sequence()==4,"snapshot");click(s,x+122,181);click(s,x+122,181);step++;}
                    case 9 -> {check(v.frame().items().size()==1,"delete");click(s,150,9);step++;}
                    case 10 -> {click(s,y,122);step++;}
                    case 11 -> {
                        check(v.index()==1 && v.frame().items().size()==2,"prior");
                        Screenshot.grab(mc,true);click(s,y,162);step++;
                    }
                    case 12 -> {click(s,y,162);step++;}
                    case 13 -> {check(v.sequence()==6 && v.frame().items().size()==2,"restore");click(s,85,9);step++;}
                    case 14 -> {Screenshot.grab(mc,true);click(s,y,128);step++;}
                    case 15 -> {
                        check(msg.startsWith("Exported"),"export");
                        ClientPlayNetworking.send(new Request("remove","1","2"));step++;
                    }
                    case 16 -> {check(msg.startsWith("Stale")&&v.sequence()==6,"revision");System.out.println("PROJECT PASS edit");mc.stop();}
                }
            }catch(Throwable t){t.printStackTrace();mc.stop();}
        });
    }
}
