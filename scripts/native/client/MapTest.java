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
                if(d==null)return;
                System.out.println("PROBE step="+phase+" operator="+d.operator()+" grid="+d.grid()+" "+d.message());
                int x=s.width-80;
                if(phase==1 && d.grid().equals("EEEL") && d.zones().equals("Harbor,,,Harbor") && !d.operator()){
                    click(s,(s.width-139)/2+1,s.height/2+4);
                    phase=200;return;
                }
                if(phase>=200){
                    if(phase==210)net.minecraft.client.Screenshot.grab(mc,true);
                    if(phase==212){
                        if(!d.grid().equals("EEEL")||!d.zones().equals("Harbor,,,Harbor"))throw new AssertionError("restart");
                        System.out.println("PROBE PASS restart Harbor,,,Harbor EEEL");mc.stop();
                    }
                    phase++;return;
                }
                if(d.width()==4000){
                    int left=(s.width-139)/2,top=s.height/2+3;
                    if(phase==1){
                        click(s,left+2,top+2);
                        s.mouseScrolled(left+2,top+2,0,1);phase++;
                    }else if(phase==2){
                        var span=s.getClass().getDeclaredField("span");span.setAccessible(true);
                        if(span.getInt(s)!=4)throw new AssertionError("zoom in");
                        s.mouseScrolled(left+2,top+2,0,-1);phase++;
                    }else if(phase==3){
                        if(tick<360)return;
                        var span=s.getClass().getDeclaredField("span");span.setAccessible(true);
                        if(span.getInt(s)!=8)throw new AssertionError("zoom out");
                        net.minecraft.client.Screenshot.grab(mc,true);phase++;
                    }else if(phase==4){
                        System.out.println("PROBE PASS large map 4000 zoom and read-only inspection");mc.stop();
                    }
                    return;
                }
                if(phase==1 && !d.operator()){
                    click(s,(s.width-139)/2+1,s.height/2+4);
                    click(s,x,95);click(s,x,95);
                    net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(
                        new ManagerNetwork.Edit(d.revision(),"protect","",new byte[]{15}));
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
                    if(!d.grid().equals("EEEL"))throw new AssertionError("reopen");
                    click(s,(s.width-139)/2-5,s.height/2-3);
                    s.mouseClicked(new MouseButtonEvent((s.width-139)/2+5,s.height/2+8,new MouseButtonInfo(0,1)),false);
                    phase=70;
                }else if(phase==70){
                    click(s,x,95); click(s,x,95);phase=8;
                }else if(phase==8 && d.grid().equals("LLLL")){
                    click(s,x,115);click(s,x,115);phase++;
                }else if(phase==9 && d.grid().equals("EEEE")){
                    click(s,(s.width-139)/2-5,s.height/2-3);
                    s.mouseClicked(new MouseButtonEvent((s.width-139)/2+5,s.height/2+8,new MouseButtonInfo(1,0)),false);
                    click(s,x,175);phase++;
                }else if(phase==10){
                    var f=s.getClass().getDeclaredField("name");f.setAccessible(true);
                    var input=(net.minecraft.client.gui.components.EditBox)f.get(s);
                    net.minecraft.client.Screenshot.grab(mc,true);
                    if(!input.visible)throw new AssertionError("zone screen");
                    input.setValue("Harbor");phase++;
                }else if(phase==11){
                    click(s,x,95);click(s,x,95);phase++;
                }else if(phase==12 && d.zones().equals("Harbor,,,Harbor")){
                    click(s,x,135);phase++;
                }else if(phase==13){
                    click(s,x,95);click(s,x,95);phase++;
                }else if(phase==14 && d.grid().equals("LEEL")){
                    click(s,(s.width-139)/2-5,s.height/2-3);
                    click(s,x,115);click(s,x,115);phase++;
                }else if(phase==15 && d.grid().equals("EEEL")){
                    click(s,x,155);phase=150;
                }else if(phase==150){
                    var f=s.getClass().getDeclaredField("coords");f.setAccessible(true);
                    var box=(net.minecraft.client.gui.components.EditBox)f.get(s);
                    if(!box.visible)throw new AssertionError("inspector");
                    box.setValue("-1 -1 0 0");click(s,x,155);phase++;
                }else if(phase==151){
                    var selected=s.getClass().getDeclaredField("selection");selected.setAccessible(true);
                    if(((java.util.BitSet)selected.get(s)).cardinality()!=4)throw new AssertionError("coordinates");
                    click(s,x,195);phase=16;
                }else if(phase==16){
                    var f=s.getClass().getDeclaredField("page");f.setAccessible(true);
                    if(f.getInt(s)!=2)throw new AssertionError("generation");
                    s.onClose();
                    if(net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("modmenu")){
                        var api=Class.forName("com.terraformersmc.modmenu.api.ModMenuApi");
                        var mod=Class.forName("net.oceancanvas.mod.integration.OceanCanvasModMenuIntegration").getConstructor().newInstance();
                        var factory=api.getMethod("getModConfigScreenFactory").invoke(mod);
                        var screen=Class.forName("com.terraformersmc.modmenu.api.ConfigScreenFactory")
                            .getMethod("create",net.minecraft.client.gui.screens.Screen.class).invoke(factory,new Object[]{null});
                        mc.gui.setScreen((NativeManagerScreen)screen);
                        System.out.println("PROBE Mod Menu factory opened");
                    }else mc.getConnection().sendCommand("oceancanvas manager");
                    phase++;
                }else if(phase==17 && d.zones().equals("Harbor,,,Harbor") && d.grid().equals("EEEL")){
                    System.out.println("PROBE PASS permissions, stale revision, scale, focus, rectangle, toggle, batch lock, zone lookup, generation, reopen");
                    mc.stop();
                }
            }catch(Exception exc){throw new RuntimeException(exc);}
        });
    }
}
