package net.oceancanvas.mod.gui;

import java.util.*;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.command.v2.*;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.oceancanvas.v2.ManagerNetwork;

public final class NativeManagerScreen extends Screen {
    private ManagerNetwork data;
    private int selected=-1, ticks;
    private UUID confirmation;
    private String note="";
    private final List<Hit> hits=new ArrayList<>();
    private record Hit(int x,int y,int w,Runnable run){}
    private NativeManagerScreen(){super(Component.literal("OceanCanvas World Manager"));}

    public static void register(){
        var key=KeyMappingHelper.registerKeyMapping(new KeyMapping("key.oceancanvas.ui",
            InputConstants.Type.KEYSYM,InputConstants.KEY_M,KeyMapping.Category.register(
            Identifier.fromNamespaceAndPath("oceancanvas","main"))));
        ClientPlayNetworking.registerGlobalReceiver(ManagerNetwork.TYPE,(p,ctx)->ctx.client().execute(()->{
            var mc=ctx.client();
            if(mc.player==null || p.width()<32 || p.width()>20000 || p.width()%2!=0)return;
            int side=2*((p.width()+1023)/1024);
            if(p.grid().length()!=side*side || !p.grid().matches("[ELVC]+"))return;
            if(mc.gui.screen() instanceof NativeManagerScreen screen)screen.receive(p);
            else if(p.open()){
                var screen=new NativeManagerScreen();
                screen.receive(p);
                mc.gui.setScreen(screen);
            }
        }));
        ClientTickEvents.END_CLIENT_TICK.register(mc->{
            while(key.consumeClick())if(mc.player!=null && mc.gui.screen()==null && mc.getConnection()!=null)
                mc.getConnection().sendCommand("oceancanvas manager");
        });
        ClientCommandRegistrationCallback.EVENT.register((d,a)->d.register(ClientCommands.literal("ocmap")
            .executes(c->{c.getSource().getClient().getConnection().sendCommand("oceancanvas manager");return 1;})));
    }

    private void receive(ManagerNetwork p){
        if(data!=null && data.width()!=p.width())selected=-1;
        if(confirmation!=null && !confirmation.equals(p.revision()))confirmation=null;
        if(!p.message().isEmpty())note=p.message();
        data=p;
    }

    private void send(String command) {
        if(minecraft.getConnection()!=null)minecraft.getConnection().sendCommand("oceancanvas manager "+command);
    }
    @Override public void tick(){
        if(++ticks%60==0)send("refresh");
    }
    @Override public boolean isPauseScreen(){return false;}
    private int side(){return 2*((data.width()+1023)/1024);}
    private int cell(){return Math.max(1,Math.min(width-159,height-64)/side());}
    private int left(){return (width-139-cell()*side())/2;}
    private int top(){return (height-cell()*side())/2+3;}
    private int at(int mx,int my){
        int x=Math.floorDiv(mx-left(),cell()), z=Math.floorDiv(my-top(),cell());
        return x<0 || x>=side() || z<0 || z>=side() ? -1 : x+z*side();
    }
    private int rx(int i){return i%side()-side()/2;}
    private int rz(int i){return i/side()-side()/2;}
    private void label(GuiGraphicsExtractor g,String s,int x,int y,int w,int color){
        g.text(font,Component.literal(font.plainSubstrByWidth(s,Math.max(1,w))),x,y,color,false);
    }
    private void button(GuiGraphicsExtractor g,int x,int y,String name,Runnable run){
        g.fill(x,y,x+123,y+17,run==null?0xff243949:0xff176574);
        label(g,name,x+6,y+5,113,run==null?0xff90a6b0:0xffffffff);
        if(run!=null)hits.add(new Hit(x,y,123,run));
    }
    private void edit(){
        if(!data.revision().equals(confirmation)){confirmation=data.revision();return;}
        boolean locked=data.grid().charAt(selected)=='L';
        send((locked?"unlock ":"protect ")+rx(selected)+" "+rz(selected)+" "+confirmation);
        confirmation=null;note="Waiting for server";
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float delta){
        hits.clear();
        int white=0xfff0faff, muted=0xffb3cbd6, x=width-132;
        g.fill(0,0,width,height,0xf4091e30);
        label(g,"OCEANCANVAS    /    World Manager",10,8,width-20,white);
        label(g,data.status(),10,21,width-20,muted);
        int hover=at(mx,my);
        for(int i=0;i<data.grid().length();i++){
            int l=left()+i%side()*cell(), t=top()+i/side()*cell();
            int color=switch(data.grid().charAt(i)){
                case 'L'->0xffcf7927; case 'V'->0xff309269; case 'E'->0xff5b7285; default->0xff186f96;
            };
            if(i==selected || i==hover)color=i==selected?white:0xff85e7ed;
            g.fill(l,t,l+Math.max(1,cell()-1),t+Math.max(1,cell()-1),color);
        }
        label(g,data.width()+" × "+data.width()+"   /   "+(data.operator()?"Admin":"View"),x,36,125,white);
        int i=selected>=0?selected:hover;
        if(i>=0){
            label(g,"Region "+rx(i)+", "+rz(i)+"  "+switch(data.grid().charAt(i)){
                case 'L'->"Protected";case 'V'->"Vanilla";case 'E'->"Edge";default->"Canvas";
            },x,51,125,white);
            label(g,"X "+rx(i)*512+" to "+(rx(i)*512+511),x,63,125,muted);
            label(g,"Z "+rz(i)*512+" to "+(rz(i)*512+511),x,74,125,muted);
        }else label(g,"Select a region",x,51,123,muted);
        boolean complete=data.status().startsWith("COMPLETE");
        boolean paused=data.status().startsWith("PAUSED");
        String action=selected>=0 && data.grid().charAt(selected)=='L'?"Unlock":"Protect";
        button(g,x,89,(confirmation==null?"":"Confirm ")+action,
            data.operator() && complete && selected>=0 ? this::edit:null);
        button(g,x,110,paused?"Resume":"Pause",data.operator() && !complete && !data.status().startsWith("FAILED")
            ? ()->send(paused?"resume":"pause"):null);
        button(g,x,131,"Refresh",()->send("refresh"));
        button(g,x,152,"Close",this::onClose);
        label(g,"Blue  Canvas    Orange  Protected    Green  Vanilla    Gray  Edge",9,height-23,width-18,muted);
        label(g,confirmation!=null?"Click again to change protection for the selected region.":
            note.isEmpty()?"Backup, Restore and Rewipe require a stopped world.":note,9,height-11,width-18,white);
    }
    @Override public boolean mouseClicked(MouseButtonEvent event,boolean twice){
        if(event.button()!=0)return super.mouseClicked(event,twice);
        int x=(int)event.x(),y=(int)event.y();
        for(var hit:hits)if(x>=hit.x && x<hit.x+hit.w && y>=hit.y && y<hit.y+17){
            hit.run.run();return true;
        }
        int target=at(x,y);
        if(target>=0){selected=target; confirmation=null; note="";}
        return true;
    }
}
