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
    private EditBox growth;
    private String preview="",incoming="",armed="";
    private int incomingCount;
    private boolean timeline;
    private String pendingHistory;
    private Path incomingFile;
    private boolean busy;
    private int visibility;
    private boolean waiting,edit,plain,hidden,confirm;
    private int tab,id,offset;
    private Kind kind=Kind.PROJECT;
    private RegionStage stage=RegionStage.RESERVED;
    private String message="Connecting";
    private String atlasToken="";
    ProjectScreen(Screen parent){super(Component.literal("OceanCanvas Projects"));this.parent=parent;}
    static void register(){
        AtlasJournal.register();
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
            fields[i].setMaxLength(i==3?1536:i==1?192:48);fields[i].setValue(old);
        }
        String before=growth==null?"0 0 0 0":growth.getValue();
        growth=addRenderableWidget(new EditBox(font,split()+9,53,width-split()-18,16,Component.literal("West north east south")));
        growth.setMaxLength(32);growth.setValue(before);
        if(view==null)read(0);
    }
    private void read(int i){send("read",""+i);}
    private void send(String action,String body){
        if(waiting)return;
        if(!ClientPlayNetworking.canSend(Request.TYPE)){message="Requires V1.6 server";return;}
        waiting=true;confirm=false;armed="";
        ClientPlayNetworking.send(new Request(action,view==null?"":""+view.sequence(),body));
    }
    private void receive(Snapshot p){
        waiting=false;message=p.message();edit=p.edit();
        atlasToken="";
        if(message.startsWith("Saved preview ") && message.contains(" confirm ")){
            int at=message.indexOf(" confirm ");
            atlasToken=message.substring(at+9);
            message=message.substring(0,at);
        }
        if(message.equals("bundle")||message.equals("bundleImages")||message.equals("timeline")){
            exportPackage(p.body(),!message.equals("bundle"));return;
        }
        String approved=pendingHistory;pendingHistory=null;
        if(p.body().isEmpty()){view=null;return;}
        if(message.startsWith("Rejected"))return;
        view=Projects.JSON.fromJson(p.body(),View.class);
        if(!message.startsWith("Preview"))preview="";
        if(message.equals("Saved"))incoming="";
        AtlasJournal.open(minecraft,view.world());
        if(approved!=null&&message.equals("Saved")){
            Path archive=incomingFile;
            Path gallery=minecraft.gameDirectory.toPath().resolve("oceancanvas/journal").resolve(java.util.UUID.fromString(view.world()).toString());
            transfer(()->PortableAssets.read(archive,true,approved,gallery),ignored->message="Timeline and gallery restored");
        }
        var list=view.frame().items();
        select(list.stream().filter(i->i.id()==id).findFirst().orElse(list.isEmpty()?null:list.getLast()));
        offset=0;
    }
    private String entryScope;
    private void here(){
        entryScope=view.current().dimension();
        var p=minecraft.player.blockPosition();
        fields[2].setValue(p.getX()+" "+p.getY()+" "+p.getZ());
    }
    private void select(Item i){
        confirm=false;
        entryScope=i==null?view.current().dimension():i.dimension();
        id=i==null?view.next():i.id();
        kind=i==null?Kind.PROJECT:i.kind();
        stage=i==null?RegionStage.RESERVED:i.stage();
        fields[0].setValue(i==null?"":i.title());fields[1].setValue(i==null?"":i.note());
        if(i==null)here();else fields[2].setValue(i.x()+" "+i.y()+" "+i.z());
        fields[3].setValue(i==null?view.frame().active()+" 0":i.parent()+(i.parentTask()==0?"":"/"+i.parentTask())+" "+i.needs()+i.extraNeeds().stream().map(n->" "+n).collect(java.util.stream.Collectors.joining()));
    }
    private int[] numbers(int i,int count){
        String input=fields[i].getValue().trim();
        if(i==3)input=input.replaceFirst("^([0-9]+)/[0-9]+(?= )","$1");
        int[] a=Arrays.stream(input.split("\\s+")).mapToInt(Integer::parseInt).toArray();
        if(i==3?a.length<2:a.length!=count)throw new IllegalArgumentException();
        return a;
    }
    private void save(){
        try{
            int[] a=numbers(2,3),b=numbers(3,2);
            var info=view.frame().items().stream().filter(item->item.id()==id).findFirst().map(Item::info).orElse(null);
            String first=fields[3].getValue().strip().split(" ")[0];
            int parent=first.contains("/")?Integer.parseInt(first.substring(first.indexOf('/')+1)):0;
            if(info==null&&parent>0)info=new Projects.TaskInfo(parent,1,1,"","","",java.util.List.of());
            if(info!=null)info=new Projects.TaskInfo(parent,info.priority(),info.weight(),info.phase(),info.plan(),info.region(),info.checks());
            send("save",Projects.JSON.toJson(new Item(id,kind,fields[0].getValue(),fields[1].getValue(),
                a[0],a[1],a[2],b[0],b[1],stage,Arrays.stream(b).skip(2).boxed().toList(),info,entryScope)));
        }catch(IllegalArgumentException e){message="Enter X Y Z and parent, then needs IDs separated by spaces";}
    }
    private void label(GuiGraphicsExtractor g,String text,int x,int y,int w,int color){
        g.text(font,Component.literal(font.plainSubstrByWidth(text,Math.max(1,w))),x,y,color,false);
    }
    private void button(GuiGraphicsExtractor g,int x,int y,int w,String text,Runnable fn){
        g.fill(x,y,x+w-2,y+15,0xff205471);
        label(g,text,x+4,y+4,w-7,WHITE);buttons.add(new Button(x,y,w,fn));
    }
    private void switchTab(int t){tab=t;confirm=false;armed="";setFocused(null);}
    @Override public boolean mouseClicked(MouseButtonEvent e,boolean twice){
        if(e.button()==0)for(Button b:buttons)
            if(e.x()>=b.x && e.x()<b.x+b.w && e.y()>=b.y && e.y()<b.y+15){
                if(!busy&&!waiting)b.action.run();return true;
            }
        return super.mouseClicked(e,twice);
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g){
        int mx=g.mouseX(),my=g.mouseY();float delta=minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        buttons.clear();
        g.fill(0,0,width,height,0xfd091c2b);
        for(int i=0;i<4;i++)fields[i].setVisible(view!=null && tab==0);
        growth.setVisible(view!=null&&tab==3);
        super.extractRenderState(g);
        button(g,5,4,68,"Projects",()->switchTab(0));
        button(g,74,4,52,"Atlas",()->switchTab(1));
        button(g,127,4,64,"Timeline",()->switchTab(2));
        button(g,192,4,47,"Reload",()->read(0));
        button(g,240,4,Math.min(76,width-283),width<354?"Grow":"Grow / files",()->switchTab(3));
        button(g,width-42,4,40,"Back",this::onClose);
        label(g,busy?"Checking local package...":waiting?"Loading...":message,6,height-12,width-10,MINT);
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
                button(g,5,42+n*16,x-10,(id==t.id()?">":"")+flag+" "+t.id()+" "+(t.dimension()==null?"":t.dimension().substring(12)+"/")+t.title(),()->select(t));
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
            if(height>=272){
                button(g,x,232,h,"Capture",()->{
                    if(id>=view.next()){message="Save this entry before capturing";return;}
                    if(!Objects.equals(entryScope,view.current().dimension())){message="Visit the entry dimension first";return;}
                    if(AtlasJournal.capture(id))minecraft.gui.setScreen(null);
                    else message="Journal storage unavailable";
                });
                button(g,x+h,232,h,"Gallery",this::gallery);
            }
        }else if(tab==3)growth(g,x,w,write);else map(g,f);
    }
    private boolean blocked(Item i,Frame f){
        return i.needs()!=0 && f.items().stream().anyMatch(t->i.requirements().contains(t.id())&&!Projects.finished(t));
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
            if(!item.worldKey().equals(f.worldKey()))continue;
            int l=6+coord(item.x(),side,d),t=28+coord(item.z(),side,d);
            g.fill(l-3,t-3,l+4,t+4,item.id()==id?0xffffbd58:MINT);
            if(!hidden&&known(item))label(g,item.title(),l+5,t-5,x-l-7,WHITE);
            buttons.addFirst(new Button(l-5,t-7,11,()->{select(item);switchTab(0);}));
        }
        label(g,tab==1?"ATLAS":"TIMELINE  "+(view.index()+1)+" / "+view.count(),x,29,w,MINT);
        label(g,(f.dimension()==null?"":f.dimension().substring(12)+" / ")+f.event(),x,43,w,WHITE);
        label(g,f.time()==0?"Initial":new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm").format(new Date(f.time())),x,56,w,WHITE);
        label(g,stats(f),x,70,w,MINT);
        if(tab==1){
            button(g,x,87,w,plain?"Show zone colors":"Show land status",()->plain=!plain);
            button(g,x,105,w,hidden?"Show labels":"Hide labels",()->hidden=!hidden);
            button(g,x,123,w,"Export SVG + JSON",()->export(f,side,zones));
            button(g,x,141,w,switch(visibility){
                case 1 -> "Labels: loaded";
                case 2 -> "Labels: visited";
                default -> "Labels: all";
            },()->visibility=(visibility+1)%3);
            if(edit){
                button(g,x,159,w,atlasToken.isEmpty()?"Find saved (15 chunks)":"Add preview to Atlas",
                    ()->send("savedAtlas",atlasToken.isEmpty()?"start":atlasToken));
                button(g,x,176,w/2,"Status",()->send("savedAtlas","status"));
                button(g,x+w/2,176,w/2,"Cancel",()->send("savedAtlas","cancel"));
                if(height>=235)label(g,"Click a pin to inspect",x,195,w,WHITE);
                if(height>=250)label(g,"Zones "+Arrays.stream(zones).filter(z->!z.isBlank()).distinct().count()
                    +" / Locked "+f.grid().chars().filter(c->c=='L').count(),x,209,w,MINT);
            }else{
                label(g,"Click a pin to inspect",x,162,w,WHITE);
                label(g,"Zones: "+Arrays.stream(zones).filter(z->!z.isBlank()).distinct().count(),x,176,w,MINT);
                label(g,"Locked cells: "+f.grid().chars().filter(c->c=='L').count(),x,190,w,MINT);
            }
        }else{
            var now=view.current();
            long added=now.items().stream().filter(a->f.items().stream().noneMatch(b->a.id()==b.id())).count();
            long removed=f.items().stream().filter(a->now.items().stream().noneMatch(b->a.id()==b.id())).count();
            long changed=now.items().stream().filter(a->!f.items().contains(a)).count()-added;
            label(g,"To present: +"+added+" -"+removed+" edited "+changed,x,86,w,WHITE);
            label(g,now.worldKey().equals(f.worldKey())&&now.grid().equals(f.grid())&&now.zones().equals(f.zones())?"Same region map":"Region map changed",x,100,w,WHITE);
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
        return visibility==0|| (item.worldKey().equals(minecraft.level.dimension().identifier().toString())&&visibleHere(item));
    }
    private boolean visibleHere(Item item){
        return (visibility==1?minecraft.level.hasChunk(item.x()>>4,item.z()>>4):AtlasJournal.known(item.x(),item.z()));
    }
    private void gallery(){
        if(!Objects.equals(entryScope,view.current().dimension())){message="Visit the entry dimension first";return;}
        var pictures=AtlasJournal.pictures(id);
        if(pictures.isEmpty()){message="No photos for this entry yet";return;}
        try{
            var page=new StringBuilder("<!doctype html><meta charset=utf-8><title>OceanCanvas gallery</title><style>body{background:#091c2b;color:white;font:18px system-ui;margin:4%}img{max-width:100%;margin-bottom:12px}</style><h1>Entry #"+id+"</h1>");
            for(Path image:pictures)page.append("<img alt='Minecraft capture' src='"+image.getFileName()+"'>");
            var path=pictures.getFirst().resolveSibling("gallery-"+id+".html");
            Files.writeString(path,page,StandardOpenOption.CREATE,StandardOpenOption.TRUNCATE_EXISTING,LinkOption.NOFOLLOW_LINKS);
            message="Journal / "+path.getParent().getParent().getFileName()+"/screenshots/"+path.getFileName();
        }catch(Exception e){message="Gallery unavailable";}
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
            if(view.index()==0&&view.sheet()!=null&&Objects.equals(view.sheet().dimension(),f.dimension()))for(var plan:view.sheet().paths()){
                if(!plan.visible())continue;
                String tag=net.oceancanvas.mod.planning.OceanCanvasBlueprintOverlay.isClosed(plan.type())?"polygon":"polyline";
                svg.append("<"+tag+" fill='none' stroke='#"+String.format(Locale.ROOT,"%06x",plan.strokeArgb()&0xffffff)+"' stroke-width='5' points='");
                for(var point:plan.points())svg.append(coord(point.x(),side,4096)+","+coord(point.z(),side,4096)+" ");
                svg.append("'/>");
            }
            for(Item item:f.items()){
                if(!item.worldKey().equals(f.worldKey()))continue;
                int x=coord(item.x(),side,4096),y=coord(item.z(),side,4096);
                svg.append("<circle cx='"+x+"' cy='"+y+"' r='14' fill='orange'/>");
                if(!hidden&&known(item))text(svg,x+20,y,item.title());
            }
            Files.writeString(dir.resolve("atlas.svg"),svg.append("</svg>"));
            Files.writeString(dir.resolve("projects.json"),Projects.JSON.toJson(f));
            Files.writeString(dir.resolve("index.html"),"<!doctype html><meta charset=utf-8><title>OceanCanvas Atlas</title><style>body{margin:0;background:#091c2b;color:white;font:16px system-ui}header{padding:1em}svg{display:block;margin:auto;width:min(100vw,90vh)}</style><header>OceanCanvas Atlas | "+f.worldKey()+" | North up | 512 blocks per cell | "+stats(f)+"</header>"+svg);
            message="Exported to oceancanvas/atlas/"+dir.getFileName();
        }catch(Exception e){message="Export failed. Check client storage.";}
    }
    private void text(StringBuilder svg,int x,int y,String value){
        svg.append("<text fill='white' font-size='32' x='"+x+"' y='"+y+"'>")
           .append(value.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;")).append("</text>");
    }
    private void growth(GuiGraphicsExtractor g,int x,int w,boolean write){
        int[] a=Arrays.stream(view.bounds().split(" ")).mapToInt(Integer::parseInt).toArray();
        int[] b=a.clone();
        boolean valid=false;
        String delta=growth.getValue().trim();
        try{
            int[] n=Arrays.stream(delta.split("\\s+")).mapToInt(Integer::parseInt).toArray();
            if(n.length==4&&Arrays.stream(n).allMatch(i->i>=0&&i<=10000)){
                valid=Arrays.stream(n).sum()>0;
                for(int i=0;i<4;i++){
                    b[i]+=i<2?-n[i]:n[i];
                    if(Math.abs(b[i])>10000||(n[i]>0&&b[i]%16!=0))valid=false;
                }
            }
        }catch(NumberFormatException ignored){}
        label(g,"EXPANSION / "+view.current().worldKey(),6,29,x-14,MINT);
        int d=Math.min(height-102,x-20);
        double scale=d/(double)Math.max(b[2]-b[0],b[3]-b[1]);
        int l=6,t=46;
        g.fill(l,t,l+(int)((b[2]-b[0])*scale),t+(int)((b[3]-b[1])*scale),valid?0xff218b7b:0xff774034);
        g.fill(l+(int)((a[0]-b[0])*scale),t+(int)((a[1]-b[1])*scale),
            l+(int)((a[2]-b[0])*scale),t+(int)((a[3]-b[1])*scale),0xff215781);
        label(g,"Now "+view.bounds(),6,t+d+4,x-11,WHITE);
        label(g,"Next "+b[0]+" "+b[1]+" "+b[2]+" "+b[3],6,t+d+17,x-11,MINT);
        label(g,"Add blocks: W N E S",x,29,w,WHITE);
        label(g,"Moved edges must align to 16",x,41,w,MINT);
        if(write)button(g,x,74,w/2,"Preview",()->{
            if(!validInput(delta)){message="Enter four nonnegative distances";return;}
            preview=delta;send("preview",delta);
        });
        if(write&&valid&&delta.equals(preview)&&!view.forecast().isEmpty()){
            button(g,x+w/2,74,w/2,armed.equals(delta)?"Confirm":"Queue",()->{
                if(armed.equals(delta))send("expand",delta);
                else{armed=delta;message="Back up first. Confirm to expand on next server startup.";}
            });
            long[] stats=Arrays.stream(view.forecast().split(" ")).mapToLong(Long::parseLong).toArray();
            label(g,"New "+stats[0]+" / old "+stats[3],x,94,w,WHITE);
            label(g,"Saved "+stats[1]+" / locked "+stats[2],x,106,w,WHITE);
            label(g,"Disk ~"+((stats[0]+127)/128)+" MiB / "+stats[4]/1048576+" free",x,118,w,WHITE);
            label(g,stats[5]==0?"ETA unavailable":"~"+((stats[0]+stats[5]-1)/stats[5])+" s at "+stats[5]+" chunks/s",x,130,w,MINT);
        }else label(g,write?"Blue existing / green proposed":"Read only",x,101,w,MINT);
        if(write){
            button(g,x,145,w/2,"All plans",()->send("bundle",""));
            button(g,x+w/2,145,w/2,"All + art",()->send("bundleImages",""));
        }else label(g,view.sheet()==null?"RECORDS ONLY":"PROJECT + PLAN",x,150,w,MINT);
        button(g,x,163,w/2,"Export",()->pack(false));
        button(g,x+w/2,163,w/2,"+ Images",()->pack(true));
        if(write&&incoming.isEmpty())button(g,x,200,w,"Timeline + art + photos",()->send("timeline",""));
        if(write&&!incoming.isEmpty())button(g,x,181,w,armed.equals("import")?"Confirm import":timeline?"Restore Timeline":"Merge "+incomingCount+" records",()->{
            if(armed.equals("import"))install();
            else{armed="import";message=timeline?"Restore all frames to empty project?":"Append as new records with remapped links?";}
        });
        else label(g,"Drop a package here to import",x,184,w,WHITE);
    }
    private boolean validInput(String value){return value.matches("[0-9 ]{7,32}");}
    private <T> void transfer(java.util.concurrent.Callable<T> task,java.util.function.Consumer<T> success){
        if(busy||waiting)return;
        busy=true;
        java.util.concurrent.CompletableFuture.supplyAsync(()->{
            try{return task.call();}catch(Exception e){throw new java.util.concurrent.CompletionException(e);}
        }).whenComplete((result,error)->minecraft.execute(()->{
            busy=false;
            if(minecraft.gui.screen()!=this)return;
            if(error!=null){message="Transfer failed. Check file, size and original images.";return;}
            success.accept(result);
        }));
    }
    private void pack(boolean images){
        var f=view.frame();
        String body=Projects.JSON.toJson(new Projects.Package("OceanCanvas/1",f.items(),f.active(),view.sheet()));
        exportPackage(body,images);
    }
    private void exportPackage(String body,boolean images){
        var dir=minecraft.gameDirectory.toPath().resolve("oceancanvas/packages");
        String world=view.world();
        transfer(()->PortableAssets.write(dir,body,images,world),path->message="oceancanvas/packages/"+path.getFileName());
    }
    private void install(){
        var selected=incomingFile;
        String approved=incoming;
        transfer(()->PortableAssets.read(selected,true,approved),body->{
            pendingHistory=timeline?approved:null;
            if(body.length()<=15000){send("import",body);return;}
            String revision=""+view.sequence();
            for(int start=0;start<body.length();){
                int end=Math.min(body.length(),start+15000);
                if(Character.isHighSurrogate(body.charAt(end-1)))end--;
                String action=start==0?"begin":end==body.length()?"finish":"part";
                ClientPlayNetworking.send(new Request(action,revision,body.substring(start,end)));
                start=end;
            }
            waiting=true;armed="";
        });
    }
    @Override public void onFilesDrop(List<Path> paths){
        if(tab!=3||!edit||view==null||view.index()!=0||busy||waiting)return;
        incoming="";armed="";
        if(paths.size()!=1){message="Drop one .oceanproject";return;}
        Path file=paths.getFirst();
        transfer(()->PortableAssets.read(file,false,""),raw->{
            var pack=Projects.unpack(raw);
            if(pack.plans()!=null&&!pack.plans().worldKey().equals(minecraft.level.dimension().identifier().toString())){
                message="Open this package in "+pack.plans().worldKey();return;
            }
            timeline=pack.timeline()!=null;
            incomingCount=pack.items().size();
            incomingFile=file;
            incoming=raw;
            message=timeline?"Restore "+Projects.history(pack).history().size()+" frames into an empty project":"Review merge: "+incomingCount+" records, "+pack.layers().size()+" sheets, "+
                pack.layers().stream().mapToInt(s->s.images().size()).sum()+" image links";
        });
    }
}
