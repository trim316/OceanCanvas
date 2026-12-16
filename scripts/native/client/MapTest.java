package test;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.input.*;
import net.oceancanvas.mod.gui.NativeManagerScreen;
import net.oceancanvas.v2.ManagerNetwork;

public class MapTest implements ClientModInitializer {
    int phase, tick, oldWidth;
    java.util.UUID before;
    void click(NativeManagerScreen screen,int x,int y){
        screen.mouseClicked(new MouseButtonEvent(x,y,new MouseButtonInfo(0,0)),false);
    }
    public void onInitializeClient(){
        ClientTickEvents.END_CLIENT_TICK.register(mc->{
            if(++tick%20!=0)return;
            if(tick>1800){System.out.println("PROBE TIMEOUT");mc.stop();return;}
            if(mc.player==null || mc.getConnection()==null){
                if(tick%100==0)System.out.println("PROBE screen "+mc.gui.screen());return;
            }
            if(phase==0){
                mc.getConnection().sendCommand("oceancanvas manager");
                phase++;return;
            }
            if(!(mc.gui.screen() instanceof NativeManagerScreen s))return;
            try{
                var field=s.getClass().getDeclaredField("data");field.setAccessible(true);
                var d=(ManagerNetwork)field.get(s);
                System.out.println("PROBE step="+phase+" operator="+d.operator()+" grid="+d.grid()+" "+d.message());
                int x=s.width-80;
                if(phase==1 && !d.operator()){
                    click(s,(s.width-139)/2+1,s.height/2+4);
                    click(s,x,95);click(s,x,95);
                    mc.getConnection().sendCommand("oceancanvas manager protect 0 0 "+d.revision());
                    phase++;
                }else if(phase==2 && d.operator()){
                    if(d.grid().contains("L"))throw new AssertionError("Non-operator wrote locks");
                    before=d.revision();click(s,x,95);phase++;
                }else if(phase==3){
                    click(s,x,95);phase++;
                }else if(phase==4 && d.grid().equals("EEEL")){
                    mc.getConnection().sendCommand("oceancanvas manager unlock 0 0 "+before);
                    phase++;
                }else if(phase==5 && d.grid().equals("EEEL")){
                    // A periodic refresh can supersede the one-shot response between samples.
                    // Check what remains visible on the screen.
                    var note=s.getClass().getDeclaredField("note");note.setAccessible(true);
                    if(note.get(s).toString().contains("Stale")){
                        oldWidth=s.width;
                        mc.options.guiScale().set(1);
                        mc.resizeGui();
                        phase++;
                    }
                }else if(phase==6){
                    if(s.width<=oldWidth)throw new AssertionError("scale");
                    System.out.println("PROBE scale "+oldWidth+" to "+s.width);
                    s.onClose();
                    if(mc.gui.screen()!=null || !mc.mouseHandler.isMouseGrabbed())throw new AssertionError("focus");
                    mc.getConnection().sendCommand("oceancanvas manager");
                    phase++;
                }else if(phase==7){
                    if(mc.mouseHandler.isMouseGrabbed())throw new AssertionError("screen focus");
                    if(d.grid().equals("EEEL")){
                        System.out.println("PROBE PASS live operator and read-only map, stale revision refused, scale and focus"); mc.stop();
                    }
                }
            }catch(Exception exc){throw new RuntimeException(exc);}
        });
    }
}
