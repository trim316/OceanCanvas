package net.oceancanvas.mod.gui;

import java.nio.file.*;
import java.util.*;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.oceancanvas.mod.project.OceanCanvasProjectData.RegionStage;
import net.oceancanvas.v2.Projects;
import net.oceancanvas.v2.Projects.*;

public final class ProjectScreen extends Screen {
    private final Screen parent;
    private record Button(int x,int y,int w,Runnable action){}
    private final List<Button> buttons=new ArrayList<>();
    private final EditBox[] fields=new EditBox[4];
    private static final String[] labels={"Title","Note","X Y Z","Parent / needs IDs"};
    private static final int WHITE=0xffe3f1fc,MINT=0xff78ebcd;
    private View view;
    private boolean waiting,edit,plain,hidden,confirm,local;
    private int tab,id,offset;
    private Kind kind=Kind.PROJECT;
    private RegionStage stage=RegionStage.RESERVED;
    private String message="Connecting";
    ProjectScreen(Screen parent){super(Component.literal("OceanCanvas Projects"));this.parent=parent;}
    static void register(){
        ClientPlayNetworking.registerGlobalReceiver(Snapshot.TYPE,(p,c)->c.client().execute(()->{
            if(c.client().gui.screen() instanceof ProjectScreen s)s.receive(p);
        }));
    }
    @Override public boolean isPauseScreen(){return false;}
    @Override public void onClose(){minecraft.gui.setScreen(parent);}
    private int split(){return width/2-12;}
    @Override protected void init(){
        for(int i=0;i<4;i++){
            String old=fields[i]==null?"":fields[i].getValue();
            fields[i]=addRenderableWidget(new EditBox(font,split()+10,43+27*i,width-split()-19,15,Component.literal(labels[i])));
            fields[i].setMaxLength(i==1?192:48);fields[i].setValue(old);
        }
        if(view==null)read(0);
    }
    private void read(int i){send("read",""+i);}
    private void send(String action,String body){
        if(waiting)return;
        if(!ClientPlayNetworking.canSend(Request.TYPE)){message="Requires V1.4 server";return;}
        waiting=true;confirm=false;
        ClientPlayNetworking.send(new Request(action,view==null?"":""+view.sequence(),body));
    }
    private void receive(Snapshot p){
        waiting=false;message=p.message();edit=p.edit();
        if(p.body().isEmpty()){view=null;return;}
        if(message.startsWith("Rejected"))return;
        view=Projects.JSON.fromJson(p.body(),View.class);
        var list=view.frame().items();
        select(list.stream().filter(i->i.id()==id).findFirst().orElse(list.isEmpty()?null:list.getLast()));
        offset=0;
    }
    private void here(){
        var p=minecraft.player.blockPosition();
        fields[2].setValue(p.getX()+" "+p.getY()+" "+p.getZ());
    }
    private void select(Item i){
        confirm=false;
        id=i==null?view.next():i.id();
        kind=i==null?Kind.PROJECT:i.kind();
        stage=i==null?RegionStage.RESERVED:i.stage();
        fields[0].setValue(i==null?"":i.title());fields[1].setValue(i==null?"":i.note());
        if(i==null)here();else fields[2].setValue(i.x()+" "+i.y()+" "+i.z());
        fields[3].setValue(i==null?view.frame().active()+" 0":i.parent()+" "+i.needs());
    }
    private int[] numbers(int i,int count){
        int[] a=Arrays.stream(fields[i].getValue().trim().split("\\s+")).mapToInt(Integer::parseInt).toArray();
        if(a.length!=count)throw new IllegalArgumentException();
        return a;
    }
    private void save(){
        try{
            int[] a=numbers(2,3),b=numbers(3,2);
            send("save",Projects.JSON.toJson(new Item(id,kind,fields[0].getValue(),fields[1].getValue(),
                a[0],a[1],a[2],b[0],b[1],stage)));
        }catch(IllegalArgumentException e){message="Enter X Y Z and two IDs separated by spaces";}
    }
    private void label(GuiGraphicsExtractor g,String text,int x,int y,int w,int color){
        g.text(font,Component.literal(font.plainSubstrByWidth(text,Math.max(1,w))),x,y,color,false);
    }
    private void button(GuiGraphicsExtractor g,int x,int y,int w,String text,Runnable fn){
        g.fill(x,y,x+w-2,y+15,0xff205471);
        label(g,text,x+4,y+4,w-7,WHITE);buttons.add(new Button(x,y,w,fn));
    }
    private void switchTab(int t){tab=t;confirm=false;setFocused(null);}
    @Override public boolean mouseClicked(MouseButtonEvent e,boolean twice){
        if(e.button()==0)for(Button b:buttons)
            if(e.x()>=b.x && e.x()<b.x+b.w && e.y()>=b.y && e.y()<b.y+15){
                if(!waiting)b.action.run();return true;
            }
        return super.mouseClicked(e,twice);
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float delta){
        buttons.clear();
        g.fill(0,0,width,height,0xfd091c2b);
        for(int i=0;i<4;i++)fields[i].visible=view!=null && tab==0;
        super.extractRenderState(g,mx,my,delta);
        button(g,5,4,68,"Projects",()->switchTab(0));
        button(g,74,4,52,"Atlas",()->switchTab(1));
        button(g,127,4,64,"Timeline",()->switchTab(2));
        button(g,192,4,56,"Reload",()->read(0));
        button(g,width-57,4,54,"Back",this::onClose);
        label(g,waiting?"Loading...":message,6,height-12,width-10,MINT);
        if(view==null)return;
        var f=view.frame();
        int x=split()+10,w=width-x-5,h=w/2;
        boolean write=edit&&view.index()==0;
        if(tab==0){
            int rows=Math.max(1,(height-84)/16);
            label(g,"Current #"+f.active()+"   "+(write?"Editor":"Read only")+"   "+(view.index()>0?"Past":""),6,29,x-12,MINT);
            for(int n=0;n<rows && offset+n<f.items().size();n++){
                var t=f.items().get(offset+n);
                String flag=Projects.finished(t)?"[+]":blocked(t,f)?"[!]":"[ ]";
                button(g,5,42+n*16,x-10,(id==t.id()?">":"")+flag+" "+t.id()+" "+t.title(),()->select(t));
            }
            button(g,5,height-35,43,"Prev",()->offset=Math.max(0,offset-rows));
            button(g,49,height-35,43,"Next",()->{if(offset+rows<f.items().size())offset+=rows;});
            if(write)button(g,93,height-35,x-98,"New",()->select(null));
            for(int i=0;i<4;i++)label(g,labels[i]+(i==0?" #"+id:""),x,32+i*27,w,MINT);
            button(g,x,143,h,kind.name(),()->kind=Kind.values()[(kind.ordinal()+1)%Kind.values().length]);
            button(g,x+h,143,h,stage.name(),()->stage=RegionStage.values()[(stage.ordinal()+1)%RegionStage.values().length]);
            if(write){
                button(g,x,160,h,"Save",this::save);
                button(g,x+h,160,h,"Here",this::here);
                button(g,x,177,h,"Current",()->send("focus",""+id));
                button(g,x+h,177,h,confirm?"Confirm":"Delete",()->{if(confirm)send("remove",""+id);else confirm=true;});
                button(g,x,194,w,"Snapshot using title",()->send("snapshot",fields[0].getValue()));
            }
            if(height>=250)label(g,stats(f),x,216,w,MINT);
            if(height>=272)button(g,x,232,w,"Capture view",()->{
                minecraft.gui.setScreen(null);
                net.minecraft.client.Screenshot.grab(minecraft,true);
            });
        }else map(g,f);
    }
    private boolean blocked(Item i,Frame f){
        return i.needs()!=0 && f.items().stream().anyMatch(t->t.id()==i.needs()&&!Projects.finished(t));
    }
    private String stats(Frame f){
        var tasks=f.items().stream().filter(i->i.kind()==Kind.TASK&&(f.active()==0||i.parent()==f.active())).toList();
        return tasks.stream().filter(Projects::finished).count()+"/"+tasks.size()+" tasks done, "+tasks.stream().filter(i->blocked(i,f)).count()+" blocked";
    }
    private int color(char cell,String zone){
        if(!plain&&!zone.isEmpty())return 0xff405060|(zone.hashCode()&0x008f9f9f);
        return switch(cell){case 'L'->0xffa96842;case 'V'->0xff31695e;case 'C'->0xff19507a;default->0xff253846;};
    }
    private int coord(int v,int side,int d){return Math.clamp(d/2+(int)((long)v*d/(512*side)),0,d-1);}
    private void map(GuiGraphicsExtractor g,Frame f){
        int d=Math.min(width-158,height-52),side=(int)Math.sqrt(f.grid().length()),x=d+14,w=width-x-5;
        String[] zones=f.zones().split(",",-1);
        for(int i=0;i<f.grid().length();i++){
            int l=6+i%side*d/side,t=28+i/side*d/side;
            g.fill(l,t,5+(i%side+1)*d/side,27+(i/side+1)*d/side,color(f.grid().charAt(i),zones[i]));
            if(!hidden&&d/side>=30)label(g,zones[i],l+3,t+4,d/side-5,WHITE);
        }
        for(Item item:f.items()){
            int l=6+coord(item.x(),side,d),t=28+coord(item.z(),side,d);
            g.fill(l-3,t-3,l+4,t+4,item.id()==id?0xffffbd58:MINT);
            if(!hidden&&known(item))label(g,item.title(),l+5,t-5,x-l-7,WHITE);
            buttons.addFirst(new Button(l-5,t-7,11,()->{select(item);switchTab(0);}));
        }
        label(g,tab==1?"ATLAS":"TIMELINE  "+(view.index()+1)+" / "+view.count(),x,29,w,MINT);
        label(g,f.event(),x,43,w,WHITE);
        label(g,f.time()==0?"Initial":new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm").format(new Date(f.time())),x,56,w,WHITE);
        label(g,stats(f),x,70,w,MINT);
        if(tab==1){
            button(g,x,87,w,plain?"Show zone colors":"Show land status",()->plain=!plain);
            button(g,x,105,w,hidden?"Show labels":"Hide labels",()->hidden=!hidden);
            button(g,x,123,w,"Export SVG + JSON",()->export(f,side,zones));
            button(g,x,141,w,local?"All pin labels":"Loaded labels only",()->local=!local);
            label(g,"Click a pin to inspect",x,162,w,WHITE);
            label(g,"Zones: "+Arrays.stream(zones).filter(z->!z.isBlank()).distinct().count(),x,176,w,MINT);
            label(g,"Locked cells: "+f.grid().chars().filter(c->c=='L').count(),x,190,w,MINT);
        }else{
            var now=view.current();
            long added=now.items().stream().filter(a->f.items().stream().noneMatch(b->a.id()==b.id())).count();
            long removed=f.items().stream().filter(a->now.items().stream().noneMatch(b->a.id()==b.id())).count();
            long changed=now.items().stream().filter(a->!f.items().contains(a)).count()-added;
            label(g,"To present: +"+added+" -"+removed+" edited "+changed,x,86,w,WHITE);
            label(g,now.grid().equals(f.grid())&&now.zones().equals(f.zones())?"Same region map":"Region map changed",x,100,w,WHITE);
            button(g,x,116,w/2,"Older",()->read(view.index()+1));
            button(g,x+w/2,116,w/2,"Newer",()->read(view.index()-1));
            button(g,x,134,w,"Present",()->read(0));
            if(edit&&view.index()>0)button(g,x,157,w,confirm?"Confirm restore":"Restore project list",()->{
                if(confirm)send("restore",""+view.index());else confirm=true;
            });
            label(g,"Terrain and locks stay",x,180,w,MINT);
        }
    }
    private boolean known(Item item){
        return !local||minecraft.level.hasChunk(item.x()>>4,item.z()>>4);
    }
    private void export(Frame f,int side,String[] zones){
        try{
            Path root=minecraft.gameDirectory.toPath().resolve("oceancanvas/atlas");
            Files.createDirectories(root);
            Path dir=Files.createTempDirectory(root,"map-");
            StringBuilder svg=new StringBuilder("<svg xmlns='http://www.w3.org/2000/svg' viewBox='0 0 4096 4096'>");
            for(int i=0;i<f.grid().length();i++){
                int a=i%side*4096/side,b=i/side*4096/side;
                svg.append(String.format(Locale.ROOT,"<rect x='%d' y='%d' width='%d' height='%d' fill='#%06x'/>",a,b,4096/side+1,4096/side+1,color(f.grid().charAt(i),zones[i])&0xffffff));
                if(!hidden)text(svg,a+5,b+34,zones[i]);
            }
            for(Item item:f.items()){
                int x=coord(item.x(),side,4096),y=coord(item.z(),side,4096);
                svg.append("<circle cx='"+x+"' cy='"+y+"' r='14' fill='orange'/>");
                if(!hidden&&known(item))text(svg,x+20,y,item.title());
            }
            Files.writeString(dir.resolve("atlas.svg"),svg.append("</svg>"));
            Files.writeString(dir.resolve("projects.json"),Projects.JSON.toJson(f));
            message="Exported to oceancanvas/atlas/"+dir.getFileName();
        }catch(Exception e){message="Export failed. Check client storage.";}
    }
    private void text(StringBuilder svg,int x,int y,String value){
        svg.append("<text fill='white' font-size='32' x='"+x+"' y='"+y+"'>")
           .append(value.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;")).append("</text>");
    }
}
