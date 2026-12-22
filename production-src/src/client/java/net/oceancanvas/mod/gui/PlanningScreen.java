package net.oceancanvas.mod.gui;

import java.nio.file.*;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.pipeline.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.levelgen.Heightmap;
import net.oceancanvas.mod.planning.*;
import net.oceancanvas.mod.project.OceanCanvasPlanningData.*;
import net.oceancanvas.v2.TerrainStudy;
import net.oceancanvas.v2.PlanChannel;
import net.oceancanvas.v2.PlanChannel.*;
import static net.oceancanvas.mod.planning.OceanCanvasBlueprintOverlay.*;

public final class PlanningScreen extends Screen {
    private static final int INK=0xffeaf6ff,MINT=0xff69ebce,MUTED=0xffabc2cf;
    private static final String[] TABS={"Draw","Shape","Images","Blueprint","Study","Tools"};
    private static final int[] COLORS={0xffffb55c,0xff57e7cd,0xffe287c8,0xff79bcff,0xffff7467,0xffeaf6ff};
    private final Screen parent;
    private final int size;
    private final List<Hit> buttons=new ArrayList<>();
    private record Hit(int x,int y,int w,Runnable fn){}
    private int tab,focus=-1,drag=-1,snap=1,analysis,band=5,sea=62,fixed=64;
    private boolean writable,waiting,importing,delete,registering,pickPixel;
    private String revision="",message="Loading plan...";
    private double cx,cz,scale,px,pz;
    private double magnify=1,offsetX,offsetZ;
    private String priorImage(){return image.notes().split("#",-1)[0];}
    private String maskNote(){
        int i=image.notes().indexOf('#');
        return i<0?"":image.notes().substring(i);
    }
    private void clip(){
        String key=priorImage();
        if(value().isEmpty()){layer("notes",key);return;}
        int[] a=nums(4);
        if(a[0]>=a[2]||a[1]>=a[3]||a[0]<-10000||a[1]<-10000||a[2]>10000||a[3]>10000)
            throw new IllegalArgumentException();
        layer("notes",key+"#"+a[0]+","+a[1]+","+a[2]+","+a[3]);
    }
    private int mx,my;
    private EditBox input;
    private Sheet sheet=new Sheet(List.of(),List.of());
    private PlanningObject vector;
    private ReferenceLayer image;
    private final List<RegistrationPoint> ties=new ArrayList<>();
    private final Deque<PlanningObject> undo=new ArrayDeque<>();
    private final Map<String,OceanCanvasReferenceAssetStore.RotatedAsset> assets=new HashMap<>();
    private int tileCount;

    PlanningScreen(Screen parent,int size){
        super(Component.literal("OceanCanvas Planning"));
        this.parent=parent;this.size=size;
    }
    @Override public boolean isPauseScreen(){return false;}
    @Override protected void init(){
        String text=input==null?"":input.getValue();
        input=addRenderableWidget(new EditBox(font,panel()+2,49,133,16,Component.literal("Name, coordinates or value")));
        input.setMaxLength(128);input.setValue(text);
        if(scale==0){
            scale=Math.max(.01,Math.min(panel(),height-60)/(double)size);
            request("read","");
        }
    }
    @Override public void onClose(){minecraft.gui.setScreen(parent);}
    private int panel(){return width-145;}
    private void request(String action,String body){
        if(waiting)return;
        if(!ClientPlayNetworking.canSend(Request.TYPE)){message="Connect to a V1.6 server";return;}
        if(body.length()>16000){message="Item too large. Simplify first.";return;}
        waiting=true;
        ClientPlayNetworking.send(new Request(action,revision,body));
    }
    public void error(String why){waiting=false;writable=false;message=why;}
    public void receive(Snapshot p,Sheet s){
        waiting=false;writable=p.edit();sheet=s;
        message=p.message().isEmpty()?"Click to trace. Right drag to pan. Scroll to zoom.":p.message();
        if(!p.message().isEmpty()&&!p.message().equals("Saved"))return;
        revision=p.revision();
        String id=vector==null?"":vector.id(),rid=image==null?"":image.id();
        vector=s.paths().stream().filter(v->v.id().equals(id)).findFirst().orElse(s.paths().isEmpty()?null:s.paths().getFirst());
        image=s.images().stream().filter(r->r.id().equals(rid)).findFirst().orElse(s.images().isEmpty()?null:s.images().getFirst());
        undo.clear();selected.clear();focus=-1;delete=false;registering=false;
    }
    private static String id(String prefix){return prefix+"_"+UUID.randomUUID().toString().replace("-","");}
    private void save(boolean remove){
        if(!writable||waiting)return;
        if(remove&&!delete){delete=true;message="Click Delete again to remove from this world";return;}
        boolean ref=tab==2;
        if(ref?image==null:vector==null)return;
        if(ref)PlanChannel.validate(image);else PlanChannel.validate(vector);
        request(ref?(remove?"dropImage":"image"):(remove?"dropPath":"path"),PlanChannel.JSON.toJson(ref?image:vector));
        delete=false;
    }
    private String value(){return input.getValue().strip();}
    private int[] nums(int count){
        int[] a=Arrays.stream(value().split("[ ,]+")).mapToInt(Integer::parseInt).toArray();
        if(a.length!=count)throw new IllegalArgumentException();
        return a;
    }
    private int number(int lo,int hi){
        int v=Integer.parseInt(value());
        if(v<lo||v>hi)throw new IllegalArgumentException();
        return v;
    }
    private void fresh(){
        vector=new PlanningObject(id("v"),"ROAD","Road",List.of(),true,false,0,"","","",COLORS[0],0x3070cab0,3,List.of(),"",false);
        focus=-1;selected.clear();undo.clear();message="Click to add points. Save to publish.";
    }
    private void update(String key,Object val){
        var json=PlanChannel.JSON.toJsonTree(vector).getAsJsonObject();
        json.add(key,PlanChannel.JSON.toJsonTree(val));
        var next=PlanChannel.JSON.fromJson(json,PlanningObject.class);
        if(!next.points().isEmpty())PlanChannel.validate(next);
        if(undo.size()==32)undo.removeFirst();
        undo.addLast(vector);vector=next;
        message="Draft changed. Save before switching items.";
    }
    private void layer(String key,Object val){
        var json=PlanChannel.JSON.toJsonTree(image).getAsJsonObject();
        json.add(key,PlanChannel.JSON.toJsonTree(val));
        var next=PlanChannel.JSON.fromJson(json,ReferenceLayer.class);
        PlanChannel.validate(next);image=next;message="Image draft. Save to share placement.";
    }
    private void points(List<Point> pts){update("points",pts);focus=Math.min(focus,pts.size()-1);}
    private void vertex(boolean insert){
        var a=nums(2);var pts=new ArrayList<>(vector.points());
        if(insert||focus<0){focus=focus<0?pts.size():focus+1;pts.add(focus,new Point(a[0],a[1]));}
        else pts.set(focus,new Point(a[0],a[1]));
        points(pts);
    }
    private void profile(){
        if(focus<0)throw new IllegalArgumentException();
        int y=number(-64,319);
        double length=OceanCanvasGeometry.length(vector.points(),false);
        double fraction=length==0?0:OceanCanvasGeometry.length(vector.points().subList(0,focus+1),false)/length;
        var list=new ArrayList<>(vector.elevationProfile());
        list.removeIf(a->Math.abs(a.along()-fraction)<.00001);
        list.add(new ElevationPoint(fraction,y));list.sort(Comparator.comparingDouble(ElevationPoint::along));
        update("elevationProfile",list);
    }
    private void next(boolean ref){
        if(ref&&!sheet.images().isEmpty()){
            var a=sheet.images();int i=0;
            while(i<a.size()&&!a.get(i).id().equals(image==null?"":image.id()))i++;
            image=a.get((i+1)%a.size());registering=false;
        }else if(!ref&&!sheet.paths().isEmpty()){
            var a=sheet.paths();int i=0;
            while(i<a.size()&&!a.get(i).id().equals(vector==null?"":vector.id()))i++;
            vector=a.get((i+1)%a.size());focus=-1;selected.clear();undo.clear();
        }
        delete=false;
    }
    @Override public void onFilesDrop(List<Path> files){
        if(files.size()==1&&Files.isDirectory(files.getFirst(),LinkOption.NOFOLLOW_LINKS)){
            if(importing)return;
            var folder=files.getFirst();
            var ids=new HashSet<String>();
            for(var layer:sheet.images())ids.add(layer.assetId());
            if(image!=null)ids.add(image.assetId());
            importing=true;message="Looking for matching reference images...";
            CompletableFuture.supplyAsync(()->{
                try{return OceanCanvasReferenceAssetStore.recoverFolder(folder,ids);}
                catch(Exception e){throw new IllegalArgumentException(e);}
            }).whenComplete((count,error)->minecraft.execute(()->{
                importing=false;
                assets.clear();OceanCanvasReferenceTextureCache.clear();
                message=error==null?"Recovered "+count+" local references":"Cannot read legacy image folder";
            }));
            return;
        }
        if(files.size()==1)load(files.getFirst(),false);
        else message="Drop one PNG or JPEG at a time";
    }
    private void load(Path path,boolean replace){
        if(importing)return;
        importing=true;tab=2;message="Preparing local tiles...";
        var target=image;
        CompletableFuture.supplyAsync(()->{
            try{return OceanCanvasReferenceAssetStore.importImage(path);}
            catch(Exception e){throw new IllegalArgumentException(e);}
        }).whenComplete((a,err)->minecraft.execute(()->{
            importing=false;
            if(err!=null){message="Cannot import. Check PNG/JPEG file and dimensions.";return;}
            assets.clear();OceanCanvasReferenceTextureCache.clear();
            if(target!=null&&target.assetId().equals(a.assetId())){
                message="Local image linked";return;
            }
            if(!writable){message="Image cached locally. Only operators can place it.";return;}
            if(replace&&target!=null&&!target.locked()){
                image=target;
                layer("notes",target.assetId()+maskNote());layer("assetId",a.assetId());
            }else{
                int half=size/2;
                String name=path.getFileName().toString();
                image=new ReferenceLayer(id("r"),name.substring(0,Math.min(name.length(),48)),a.assetId(),true,.6,false,
                    -half,-half,half,half,0,sheet.images().size(),List.of(),"");
            }
            registering=false;message="Local image ready. Save placement. Pixels stay on this device.";
        }));
    }
    private void fromFolder(boolean replace){
        Path dir=minecraft.gameDirectory.toPath().resolve("oceancanvas/imports");
        try{
            Files.createDirectories(dir);
            Path path=dir.resolve(value());
            if(!dir.equals(path.getParent())||!Files.isRegularFile(path,LinkOption.NOFOLLOW_LINKS))throw new IllegalArgumentException();
            load(path,replace);
        }catch(Exception e){message="Enter a filename in oceancanvas/imports or drop a PNG/JPEG";}
    }
    private void bounds(){
        int[] a=nums(4);
        var next=new ReferenceLayer(image.id(),image.name(),image.assetId(),image.visible(),image.opacity(),image.locked(),
            a[0],a[1],a[2],a[3],image.rotationDegrees(),image.drawOrder(),List.of(),image.notes());
        PlanChannel.validate(next);image=next;registering=false;message="Bounds changed. Save placement.";
    }
    private void tie(int x,int y)throws Exception{
        if(pickPixel){
            var a=OceanCanvasReferenceAssetStore.assetInfo(image.assetId());
            double f=thumbnailScale(a);
            px=(x-panel()/2-offsetX)/f+a.width()/2.;pz=(y-height/2-offsetZ)/f+a.height()/2.;
            if(px<0||pz<0||px>a.width()||pz>a.height())throw new IllegalArgumentException();
            pickPixel=false;message="Pick corresponding world point";
        }else{
            ties.add(new RegistrationPoint(px,pz,wx(x),wz(y)));
            pickPixel=true;message=ties.size()+" pairs. Apply at 2/3 or add four corners in order.";
            if(ties.size()==4)applyTies();
        }
    }
    private void applyTies(){
        var controls=ties.stream().map(t->new OceanCanvasReferenceRegistration.ControlPoint(t.imageX(),t.imageY(),t.worldX(),t.worldZ())).toList();
        var affine=OceanCanvasReferenceRegistration.solve(controls);
        if(Math.abs(affine.determinant())<1e-8)throw new IllegalArgumentException();
        layer("registrationPoints",List.copyOf(ties));registering=false;
    }
    private double thumbnailScale(OceanCanvasReferenceAssetStore.ImportedAsset a){
        return magnify*Math.min((panel()-12.)/a.width(),(height-65.)/a.height());
    }
    private int x(double world){return (int)Math.round(panel()/2+(world-cx)*scale);}
    private int y(double world){return (int)Math.round(height/2+(world-cz)*scale);}
    private int wx(double x){return (int)Math.round((x-panel()/2)/scale+cx);}
    private int wz(double y){return (int)Math.round((y-height/2)/scale+cz);}
    private boolean map(double x,double y){return x>=0&&x<panel()-4&&y>25&&y<height-26;}
    private void label(GuiGraphicsExtractor g,String text,int x,int y,int limit,int color){
        g.text(font,Component.literal(font.plainSubstrByWidth(text,Math.max(1,limit))),x,y,color,false);
    }
    private void line(GuiGraphicsExtractor g,int a,int b,int c,int d,int color,int radius){
        if(Math.max(a,c)<0||Math.min(a,c)>=panel()||Math.max(b,d)<24||Math.min(b,d)>=height-24)return;
        int n=Math.max(1,Math.max(Math.abs(a-c),Math.abs(b-d)));
        double start=0,end=1;
        if(a!=c){
            double p=(double)-a/(c-a),q=(double)(panel()-a)/(c-a);
            start=Math.max(start,Math.min(p,q));end=Math.min(end,Math.max(p,q));
        }
        if(b!=d){
            double p=(double)-b/(d-b),q=(double)(height-b)/(d-b);
            start=Math.max(start,Math.min(p,q));end=Math.min(end,Math.max(p,q));
        }
        for(int k=(int)(n*start);k<=n*end;k++){
            double t=k/(double)n;
            int xx=(int)Math.round(a+(c-a)*t),yy=(int)Math.round(b+(d-b)*t);
            g.fill(xx-radius,yy-radius,xx+radius+1,yy+radius+1,color);
        }
    }
    private void drawVector(GuiGraphicsExtractor g,PlanningObject v,boolean active){
        if(v==null||v.points().isEmpty()||!v.visible())return;
        if(!active&&!v.scenarioId().isEmpty()&&!NativePlans.scenario.equals(v.scenarioId()))return;
        List<int[]> path=v.points().stream().map(p->new int[]{p.x(),p.z()}).toList();
        if(v.guideData().contains("BEZIER="))path=bezierPoints(path,parseBezierHandles(v.guideData()));
        else if(v.guideData().contains("SMOOTH"))path=smoothPoints(path);
        double[] widths=variableWidth(v.guideData(),v.widthBlocks());
        int n=path.size(),radius=Math.min(5,(int)(scale*v.widthBlocks()/2));
        for(int i=1;i<n+(isClosed(v.type())?1:0);i++){
            var a=path.get(i-1);var b=path.get(i%n);
            double t=i/(double)n;
            radius=Math.min(12,(int)(scale*(widths[0]+(widths[1]-widths[0])*t)/2));
            line(g,x(a[0]),y(a[1]),x(b[0]),y(b[1]),v.strokeArgb(),radius);
        }
        int j=0;
        for(var p:v.points()){
            int a=x(p.x()),b=y(p.z());
            if(active||n==1)g.fill(a-2,b-2,a+3,b+3,active&&selected.get(j)?0xffff875c:active&&j==focus?MINT:INK);
            if(j++==0)label(g,(v.implemented()?"+ ":"")+v.name(),a+5,b-11,105,v.strokeArgb());
        }
    }
    private void drawImage(GuiGraphicsExtractor g,ReferenceLayer r,boolean preview){
        int[] c=r==null||preview?null:NativePlans.clip(r);
        if(c!=null){
            int l=x(c[0]),t=y(c[1]),u=x(c[2]),v=y(c[3]);
            if(l>=u||t>=v)return;
            g.enableScissor(l,t,u,v);
        }
        try{drawTiles(g,r,preview);}finally{if(c!=null)g.disableScissor();}
    }
    private void drawTiles(GuiGraphicsExtractor g,ReferenceLayer r,boolean preview){
        if(r==null||!r.visible()&&!preview||!OceanCanvasReferenceAssetStore.exists(r.assetId()))return;
        try{
            var ref=NativePlans.ref(r);
            String key=preview?r.assetId():r.assetId()+":"+r.rotationDegrees()+":"+ref.registrationPoints();
            var a=assets.get(key);
            if(a==null){
                a=!preview&&!r.registrationPoints().isEmpty()?OceanCanvasReferenceAssetStore.affineRegisteredAsset(r.assetId(),ref.registrationPoints()):
                    OceanCanvasReferenceAssetStore.rotatedAsset(r.assetId(),preview?0:r.rotationDegrees());
                assets.put(key,a);
            }
            double left,top,w,h;
            if(preview){
                double f=thumbnailScale(OceanCanvasReferenceAssetStore.assetInfo(r.assetId()));
                w=a.width()*f;h=a.height()*f;left=panel()/2-w/2+offsetX;top=height/2-h/2+offsetZ;
            }else{
                double[] b=referenceWorldBounds(ref);
                left=x(b[0]);top=y(b[1]);w=x(b[2])-left;h=y(b[3])-top;
            }
            if(lens){left=mx+(left-mx)*4;top=my+(top-my)*4;w*=4;h*=4;}
            if(w<1||h<1||left+w<0||top+h<0||left>=panel()||top>=height)return;
            int lod=0,sw=a.width(),sh=a.height();
            while(lod+1<a.levels() && sw>w*1.6 && sh>h*1.6){sw=(sw+1)/2;sh=(sh+1)/2;lod++;}
            for(int u=0;u<sw;u+=256)for(int v=0;v<sh;v+=256){
                int tw=Math.min(256,sw-u),th=Math.min(256,sh-v);
                int x0=(int)Math.round(left+w*u/sw),y0=(int)Math.round(top+h*v/sh);
                int x1=(int)Math.round(left+w*(u+tw)/sw),y1=(int)Math.round(top+h*(v+th)/sh);
                if(x1<0||y1<0||x0>=panel()||y0>=height||x0>=x1||y0>=y1)continue;
                var tex=OceanCanvasReferenceTextureCache.texture(a.cacheId(),lod,u/256,v/256,preview?1:r.opacity());
                if(tex!=null){
                    g.blit(net.minecraft.client.gui.GuiPipeline.TEXTURED,tex,x0,y0,0,0,x1-x0,y1-y0,tw,th,256,256);
                    tileCount++;if(lens)lensTiles++;
                }
            }
        }catch(Exception e){message="Cannot display this transform. Check the source and anchors.";}
    }
    private int floor(int x,int z){
        var world=minecraft.level;
        if(world==null || !world.hasChunk(x>>4,z>>4))return -999;
        return world.getHeight(Heightmap.Types.OCEAN_FLOOR,x,z)-1;
    }
    private static final String[] MODES={"Off","Sea","Slope","Contours","Drainage","Y deviation","Coast","Catchment","Plan cut/fill","Coast delta","Pond depth","Spill flow","Watersheds"};
    private TerrainStudy.Route route(){
        return new TerrainStudy.Route(vector.points().stream().map(p->new int[]{p.x(),p.z()}).toArray(int[][]::new));
    }
    private void runoff(GuiGraphicsExtractor g){
        int step=Math.max(6,Math.max(panel(),height)/140);
        int w=(panel()+step-1)/step,h=Math.max(0,(height-52)/step);
        int[] grid=new int[w*h];
        for(int i=0;i<grid.length;i++)grid[i]=floor(wx(i%w*step),wz(26+i/w*step));
        var flood=analysis>=10?TerrainStudy.flood(grid,w):null;
        var flow=flood==null?TerrainStudy.drainage(grid,w):flood.flow();
        for(int i=0;i<grid.length;i++){
            int sink=flow.outlet()[i];
            if(sink<0)continue;
            int x=i%w*step,y=26+i/w*step;
            int rgb=analysis==10?(flood.depth()[i]==0?0x505c4e:0x0060ff+(Math.min(15,flood.depth()[i])<<11)):
                analysis==7||analysis==12?0x405050|((sink*0x9145cb)&0x9f9faf):
                flow.downstream()[i]<0?0xecab52:flow.accumulation()[i]>=band?0x3aa6fa:0x44768e;
            g.fill(x,y,x+step,y+step,rgb|(alpha<<24));
        }
    }
    private void routeDelta(GuiGraphicsExtractor g){
        if(vector==null||vector.points().size()<2)return;
        var path=route();
        String profile=vector.elevationProfile().stream().map(e->e.along()+","+e.y()).collect(java.util.stream.Collectors.joining(";"));
        int samples=Math.clamp((int)Math.ceil(path.length()),1,4096);
        for(int i=0;i<=samples;i++){
            double t=i/(double)samples;
            int bx=path.coordinate(t,0),bz=path.coordinate(t,1);
            int actual=floor(bx,bz);
            if(actual==-999)continue;
            double target=elevationAt(profile,t,fixed);
            int rgb=analysis==8?Math.abs(actual-target)<band?0x53e29b:actual>target?0xf58b42:0x4389ec:
                (actual<sea)==(target<sea)?0x53e29b:actual<sea?0x4389ec:0xf58b42;
            int px=x(bx),py=y(bz);
            g.fill(px-7,py-7,px+8,py+8,rgb|(alpha<<24));
        }
    }
    private void study(GuiGraphicsExtractor g){
        if(analysis==0||minecraft.level==null)return;
        if(analysis==4||analysis==7||analysis>=10){runoff(g);return;}
        if(analysis>=8){routeDelta(g);return;}
        for(int u=0;u<panel();u+=9)for(int v=26;v<height-25;v+=9){
            int a=wx(u),b=wz(v),f=floor(a,b);
            if(f==-999)continue;
            int east=floor(a+1,b),south=floor(a,b+1),west=floor(a-1,b),north=floor(a,b-1);
            if(Math.min(Math.min(east,south),Math.min(west,north))==-999)continue;
            int min=Math.min(Math.min(east,south),Math.min(west,north)),max=Math.max(Math.max(east,south),Math.max(west,north));
            int color=switch(analysis){
                case 1 -> f<sea?0x80007bd2:0x805db364;
                case 2 -> max-min>=band?0xaffe8244:0x706acf94;
                case 3 -> Math.floorDiv(min,band)!=Math.floorDiv(max,band)?0xb0ffe384:0x1534a6cc;
                case 4 -> min>f?0xb35288ee:min==f?0x405f7a9f:0x8059d6a2;
                case 5 -> Math.abs(f-fixed)<band?0x8053e29b:f>fixed?0xaff58b42:0x9c4389ec;
                default -> min<sea&&max>=sea?0xffffd466:0x20152542;
            };
            g.fill(u,v,u+9,v+9,(color&0xffffff)|((alpha*(color>>>24)/255)<<24));
        }
    }
    private void section(GuiGraphicsExtractor g){
        if(vector==null||vector.points().size()<2)return;
        int bottom=height-28;
        g.fill(1,bottom-55,panel()-3,bottom,0xf014283d);
        var path=route();
        String profile=vector.elevationProfile().stream().map(e->e.along()+","+e.y()).collect(java.util.stream.Collectors.joining(";"));
        int count=0;
        for(int i=2;i<panel()-4;i++){
            double t=(i-2.)/(panel()-7.);
            int h=floor(path.coordinate(t,0),path.coordinate(t,1));
            if(h==-999)continue;
            count++;
            int yy=bottom-20-Math.clamp((h-sea)/band,-18,18);
            g.fill(i,yy,i+1,bottom,0xff27928f);
            int target=bottom-20-Math.clamp((int)Math.round((elevationAt(profile,t,fixed)-sea)/band),-18,18);
            g.fill(i,target-1,i+1,target+1,0xffffb55c);
        }
        g.fill(1,bottom-20,panel()-3,bottom-19,INK);
        label(g,"End-to-end section / "+count+" loaded samples",6,bottom-52,panel()-12,INK);
    }
    private void button(GuiGraphicsExtractor g,int left,int top,int w,String title,Runnable fn){
        boolean hover=mx>=left&&mx<left+w&&my>=top&&my<top+16;
        g.fill(left,top,left+w,top+16,fn==null?0xff213445:hover?0xff218182:0xff16556a);
        label(g,title,left+4,top+4,w-6,fn==null?0xff7892a7:INK);
        if(fn!=null)buttons.add(new Hit(left,top,w,fn));
    }
    private void pair(GuiGraphicsExtractor g,int row,String a,Runnable l,String b,Runnable r){
        button(g,panel(),70+row*18,68,a,l);button(g,panel()+70,70+row*18,68,b,r);
    }
    private void wide(GuiGraphicsExtractor g,int row,String title,Runnable fn){
        button(g,panel(),70+row*18,138,title,fn);
    }
    private void transform(String op){
        var p=vector.points();if(p.isEmpty())return;
        var origin=p.getFirst();
        switch(op){
            case "move" -> {var a=nums(2);points(OceanCanvasGeometry.translate(p,a[0],a[1]));}
            case "rotate" -> points(OceanCanvasGeometry.rotate(p,number(-360,360),origin.x(),origin.z()));
            case "scale" -> {double k=Double.parseDouble(value());if(!(k>0&&k<=100))throw new IllegalArgumentException();points(OceanCanvasGeometry.scale(p,k,k,origin.x(),origin.z()));}
            case "simplify" -> points(OceanCanvasGeometry.simplify(p,number(1,1000)));
        }
    }
    private boolean lens;
    private int lensTiles;
    private int stampSize;
    private double ghostScale;
    private void stamp(){
        int width=number(1,2048);
        int x=(int)Math.round(cx)-width/2,z=(int)Math.round(cz)-width/2;
        if(x< -10000||z< -10000||x+width>10000||z+width>10000)throw new IllegalArgumentException();
        if(vector!=null&&!sheet.paths().contains(vector)){
            message="Save or reload the current draft first";return;
        }
        fresh();
        update("type","FREEFORM_AREA");update("name","Reference "+width+" m");
        points(List.of(new Point(x,z),new Point(x+width,z),new Point(x+width,z+width),new Point(x,z+width)));
        tab=0;message="Reference square at map center. Save to publish.";
    }
    private void ghost(GuiGraphicsExtractor g){
        if(stampSize>0&&map(mx,my)){
            int r=(int)Math.round(scale*stampSize*.5);
            g.fill(mx-r,my-r,mx+r+1,my+r+1,0x55ffca51);
            label(g,stampSize+" m",mx+4,my+4,90,INK);
        }
        if(ghostScale<=0||vector==null||vector.points().size()<2)return;
        var origin=vector.points().getFirst();
        var path=OceanCanvasGeometry.scale(vector.points(),ghostScale,ghostScale,origin.x(),origin.z());
        boolean closed=isClosed(vector.type());
        for(int i=1;i<path.size()+(closed?1:0);i++){
            var a=path.get(i-1);var b=path.get(i%path.size());
            line(g,x(a.x()),y(a.z()),x(b.x()),y(b.z()),0xffffcd54,0);
        }
        double distance=OceanCanvasGeometry.length(path,closed);
        label(g,Math.round(distance)+" m / "+Math.round(distance/4.3)+" s walk / "+
            Math.round(OceanCanvasGeometry.area(path))+" m2",6,27,panel()-12,INK);
    }
    private void controls(GuiGraphicsExtractor g){
        var v=vector;var r=image;
        boolean can=writable&&!waiting;
        boolean edit=can&&v!=null&&!v.locked(),ref=can&&r!=null&&!r.locked()&&!importing;
        label(g,tab==2?(r==null?"No reference":r.name()):(v==null?"No path":v.type()+" / "+v.name()),panel(),28,138,MINT);
        label(g,tab==2?"Filename or X Z X Z":tab==3?"Height / opacity %":tab==4?"Level or interval":"Name / X Z / number",panel(),39,138,MUTED);
        if(tab>=5){tools(g,edit);return;}
        if(tab==0){
            pair(g,0,"New",can?this::fresh:null,"Next",()->next(false));
            pair(g,1,"Type",edit?()->{
                var types=ObjectType.values();
                String type=value().toUpperCase(Locale.ROOT);
                try{type=ObjectType.valueOf(type).name();}catch(Exception e){type=types[(v.parsedType().ordinal()+1)%types.length].name();}
                update("type",type);
            }:null,"Rename",edit?()->update("name",value()):null);
            pair(g,2,"Grid "+snap,()->snap=snap==64?1:snap*2,"Undo",edit&&!undo.isEmpty()?()->{vector=undo.removeLast();focus=-1;}:null);
            pair(g,3,v!=null&&!v.guideData().contains("SMOOTH")?"Smooth":"Straight",edit?()->instruction("SMOOTH",v.guideData().contains("SMOOTH")?"":"SMOOTH"):null,
                "Color",edit?()->{int i=0;while(i<COLORS.length&&COLORS[i]!=v.strokeArgb())i++;update("strokeArgb",COLORS[(i+1)%COLORS.length]);}:null);
            pair(g,4,"Width",edit?()->update("widthBlocks",number(1,256)):null,"Set Y",edit?this::profile:null);
            pair(g,5,v!=null&&v.visible()?"Hide":"Show",edit?()->update("visible",!v.visible()):null,
                v!=null&&v.locked()?"Unlock":"Lock",can&&v!=null?()->update("locked",!v.locked()):null);
            pair(g,6,"Save",can&&v!=null?()->save(false):null,delete?"Really?":"Delete",edit?()->save(true):null);
            wide(g,7,"Reload saved plan",()->request("read",""));
        }else if(tab==1){
            pair(g,0,"Set X Z",edit?()->vertex(false):null,"Insert",edit?()->vertex(true):null);
            pair(g,1,"Remove",edit&&focus>=0?()->{var pts=new ArrayList<>(v.points());pts.remove(focus);points(pts);}:null,"Simplify",edit?()->transform("simplify"):null);
            pair(g,2,"Rotate",edit?()->transform("rotate"):null,"Scale",edit?()->transform("scale"):null);
            pair(g,3,"Move X Z",edit?()->transform("move"):null,"Clear Y",edit?()->update("elevationProfile",List.of()):null);
            pair(g,4,"Scenario",edit?()->{update("scenarioId",value());NativePlans.scenario=vector.scenarioId();}:null,
                "View set",()->NativePlans.scenario=value().toLowerCase(Locale.ROOT));
            pair(g,5,v!=null&&v.implemented()?"Built":"Planned",edit?()->update("implemented",!v.implemented()):null,
                "Duplicate",can&&v!=null?()->{update("id",id("v"));undo.clear();}:null);
            pair(g,6,"Save",can&&v!=null?()->save(false):null,"Next",()->next(false));
            wide(g,7,"Back to draw",()->tab=0);
        }else if(tab==2){
            pair(g,0,"Import",!importing?()->fromFolder(false):null,"Next",()->next(true));
            pair(g,1,"Bounds",ref?this::bounds:null,"Rotate",ref?()->{layer("rotationDegrees",number(-360,360));layer("registrationPoints",List.of());}:null);
            pair(g,2,"Opacity",ref?()->layer("opacity",number(10,100)/100.):null,
                r!=null&&r.visible()?"Hide":"Show",ref?()->layer("visible",!r.visible()):null);
            pair(g,3,registering?"Cancel":"Register",ref?()->{
                registering=!registering;pickPixel=true;magnify=1;offsetX=offsetZ=0;ties.clear();message=registering?"Pick a pixel on the source":"Cancelled";
            }:null,"Apply",ref&&registering&&ties.size()>=2?this::applyTies:null);
            pair(g,4,"Replace",ref?()->fromFolder(true):null,"Swap A/B",ref&&priorImage().matches("[a-f0-9]{64}")?()->{
                layer("assetId",priorImage());layer("notes",r.assetId()+maskNote());
            }:null);
            pair(g,5,"Rename",ref?()->layer("name",value()):null,
                r!=null&&r.locked()?"Unlock":"Lock",can&&r!=null?()->layer("locked",!r.locked()):null);
            pair(g,6,"Save",can&&r!=null?()->save(false):null,delete?"Really?":"Delete",ref?()->save(true):null);
            pair(g,7,"Clip",ref?this::clip:null,"Reload",()->request("read",""));
        }else if(tab==3){
            wide(g,0,"Height: "+projectionMode(),OceanCanvasBlueprintOverlay::cycleProjection);
            wide(g,1,"Depth: "+depthMode(),OceanCanvasBlueprintOverlay::cycleDepthMode);
            wide(g,2,"Detail: "+performancePreset(),OceanCanvasBlueprintOverlay::cyclePerformancePreset);
            pair(g,3,"Fixed Y",()->{fixed=number(-64,319);setFixedY(fixed);setProjectionMode(ProjectionMode.FIXED_Y);},
                "Opacity",()->setOpacity(number(5,100)/100f));
            wide(g,4,"Range in blocks",()->setRenderDistance(number(64,4096)));
            wide(g,5,enabled()?"Disable Blueprint":"Enable Blueprint",OceanCanvasBlueprintOverlay::toggle);
            wide(g,6,"View saved in world",()->{NativePlans.show(sheet);setEnabled(true);minecraft.gui.setScreen(null);});
            wide(g,7,"Return to manager",this::onClose);
        }else{
            wide(g,0,"Layer: "+MODES[analysis],()->analysis=(analysis+1)%MODES.length);
            pair(g,1,"Sea "+sea,()->sea=number(-64,319),"Band "+band,()->band=number(1,128));
            wide(g,2,"Deviation Y: "+fixed,()->fixed=number(-64,319));
            wide(g,3,"Center on player",()->{cx=minecraft.player.getX();cz=minecraft.player.getZ();scale=2;});
            wide(g,4,"Fit canvas",()->{cx=cz=0;scale=Math.min(panel(),height-60)/(double)size;});
            wide(g,5,"Center at X Z",()->{var a=nums(2);cx=Math.clamp(a[0],-10000,10000);cz=Math.clamp(a[1],-10000,10000);});
            wide(g,6,"Focus path",v==null?null:()->{var b=OceanCanvasGeometry.bounds(v.points());cx=(b.minX()+b.maxX())/2.;cz=(b.minZ()+b.maxZ())/2.;scale=Math.min(8,Math.min(panel(),height-100)/(double)Math.max(1,Math.max(b.width(),b.height())+10));});
            pair(g,7,"Next path",()->next(false),"Scale lab",()->tab=7);
        }
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g){
        int mouseX=g.mouseX(),mouseY=g.mouseY();float delta=minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        buttons.clear();tileCount=0;mx=mouseX;my=mouseY;
        g.fill(0,0,width,height,0xfc091d2e);g.fill(0,0,width,22,0xff102e40);
        int tw=Math.min(78,(width-32)/6);
        for(int i=0;i<TABS.length;i++){
            int k=i;
            button(g,4+i*tw,3,tw-2,TABS[i],()->{tab=k;delete=false;registering=false;setFocused(null);message="";});
            if(i==tab)g.fill(4+i*tw,19,2+(i+1)*tw,21,MINT);
        }
        button(g,width-26,3,22," X",this::onClose);
        g.enableScissor(0,24,panel()-4,height-25);
        if(tab==2&&registering&&pickPixel){
            drawImage(g,image,true);
            if(map(mx,my)){
                g.enableScissor(mx-32,my-32,mx+33,my+33);
                lens=true;
                try{drawImage(g,image,true);}finally{lens=false;g.disableScissor();}
            }
            g.fill(mx-9,my,mx+10,my+1,INK);g.fill(mx,my-9,mx+1,my+10,INK);
        }
        else{
            g.fill(x(-size/2),y(-size/2),x(size/2),y(size/2),0xff103d53);
            for(var r:sheet.images())if(image==null||!r.id().equals(image.id()))drawImage(g,r,false);
            drawImage(g,image,false);
            int grid=512;
            while(grid*scale<26)grid*=2;
            while(grid*scale>125 && grid>1)grid/=2;
            for(int a=-10240;a<=10240;a+=grid){
                int u=x(a),v=y(a);
                if(u>=0&&u<panel())g.fill(u,24,u+1,height-25,0x4077bfce);
                if(v>=24&&v<height-25)g.fill(0,v,panel(),v+1,0x4077bfce);
            }
            if(tab==4)study(g);
            if(!solo)for(var v:sheet.paths())if(vector==null||!v.id().equals(vector.id()))drawVector(g,v,false);
            drawVector(g,vector,true);
            drawTrace(g);
            if(tab==7)ghost(g);
            if(minecraft.player!=null){
                int a=x(minecraft.player.getX()),b=y(minecraft.player.getZ());g.fill(a-2,b-2,a+3,b+3,0xffffdb62);
            }
            if(tab==4)section(g);
            if(tab==4 && vector!=null&&!vector.points().isEmpty()&&map(mx,my)){
                var last=vector.points().getLast();
                line(g,x(last.x()),y(last.z()),mx,my,MINT,0);
                label(g,Math.round(Math.hypot(wx(mx)-last.x(),wz(my)-last.z()))+" m",mx+4,my,85,MINT);
            }
        }
        g.disableScissor();
        controls(g);
        String status=(writable?"":"View only / ")+"X "+wx(mx)+" Z "+wz(my);
        if(tab==2 && image!=null)status+="  "+(OceanCanvasReferenceAssetStore.exists(image.assetId())?image.assetId().substring(0,10):"Missing image: drop original")+"  "+tileCount+(tileCount==1?" tile":" tiles");
        else if(vector!=null)status+="  "+vector.points().size()+" pts   "+Math.round(OceanCanvasGeometry.length(vector.points(),false))+" m   "+Math.round(OceanCanvasGeometry.area(vector.points()))+" m2   "+vector.elevationProfile().size()+" heights";
        label(g,status,5,height-23,width-10,MINT);
        label(g,message.isEmpty()?switch(tab){
            case 2 -> "Drop PNG/JPEG or enter a file in oceancanvas/imports";
            case 3 -> "Blueprint uses saved items. Press M to reopen the map.";
            case 7 -> "Enter a percentage or a square width. Gold previews are temporary.";
            case 5 -> "Drag with the selected tool. Lasso selects vertices on this path.";
            case 4 -> switch(analysis){
                case 4 -> "Runoff: blue above band, gold sinks. Loaded samples only.";
                case 10 -> "Pond depth to spill. Brighter cyan = deeper, capped at 15 blocks.";
                case 11 -> "Flow after depressions spill. Blue above band, gold outlets.";
                case 12 -> "Spill watersheds. Unknown neighbours and grid edges drain freely.";
                case 7 -> "Colors group samples draining to the same local outlet.";
                case 8,9 -> "Route: orange cut, blue fill, green within band or same shore side.";
                default -> "Loaded terrain only. Section follows the control vertices.";
            };
            default -> "Click to draw. Drag handles. Right drag to pan. Scroll to zoom.";
        }:message,5,height-11,width-10,INK);
        super.extractRenderState(g);
    }
    private static final String[] TOOLS={"Point","Brush","Lasso","Rectangle","Handles","Close path","Join paths"};
    private static final String[] COMBINE={"Replace","Add","Subtract","Intersect"};
    private int tool,combine,alpha=145;
    private final BitSet selected=new BitSet();
    private final List<Point> trace=new ArrayList<>();
    private boolean solo;
    private Point start;
    private void instruction(String key,String val){
        var parts=new ArrayList<>(Arrays.asList(vector.guideData().split(";")));
        parts.removeIf(t->t.isEmpty() || t.startsWith(key) || key.equals("BEZIER")&&t.equals("SMOOTH") || key.equals("SMOOTH")&&t.startsWith("BEZIER"));
        if(!val.isEmpty())parts.add(val);
        update("guideData",String.join(";",parts));
    }
    private void handle(int dx,int dz){
        if(focus<0)return;
        var handles=parseBezierHandles(vector.guideData());
        handles.put(focus,new int[]{-dx,-dz,dx,dz});
        var pack=new StringJoiner("/");
        handles.forEach((i,a)->pack.add(i+","+a[0]+","+a[1]+","+a[2]+","+a[3]));
        instruction("BEZIER","BEZIER="+pack);
    }
    private void selectTrace(){
        if(trace.size()<3)return;
        var area=new java.awt.Polygon();
        for(var pt:trace)area.addPoint(pt.x(),pt.z());
        var found=new BitSet();
        for(int i=0;i<vector.points().size();i++){
            var pt=vector.points().get(i);
            if(area.contains(pt.x(),pt.z()))found.set(i);
        }
        switch(combine){
            case 0 -> {selected.clear();selected.or(found);}
            case 1 -> selected.or(found);
            case 2 -> selected.andNot(found);
            case 3 -> selected.and(found);
        }
        message=selected.cardinality()+" vertices selected. Enter X Z offset and Move.";
    }
    private void movePicked(){
        int[] a=nums(2);
        var pts=new ArrayList<>(vector.points());
        for(int i=0;i<pts.size();i++)if(selected.get(i)){
            var q=pts.get(i);
            pts.set(i,new Point(q.x()+a[0],q.z()+a[1]));
        }
        points(pts);
    }
    private static int crossings(List<Point> pts,boolean closed){
        int n=pts.size(),edges=closed?n:n-1;
        int count=0;
        for(int i=0;i<edges;i++){
            var a=pts.get(i);var b=pts.get((i+1)%n);
            for(int j=i+2;j<edges;j++){
                if(closed&&i==0&&j==edges-1)continue;
                var c=pts.get(j);var d=pts.get((j+1)%n);
                if(java.awt.geom.Line2D.linesIntersect(a.x(),a.z(),b.x(),b.z(),c.x(),c.z(),d.x(),d.z()))count++;
            }
        }
        return count;
    }
    private static java.awt.geom.Area polygon(List<Point> points){
        if(points.size()<3||points.size()>512||crossings(points,true)>0)throw new IllegalArgumentException();
        var path=new java.awt.geom.Path2D.Double(java.awt.geom.Path2D.WIND_EVEN_ODD);
        path.moveTo(points.getFirst().x(),points.getFirst().z());
        for(int i=1;i<points.size();i++)path.lineTo(points.get(i).x(),points.get(i).z());
        path.closePath();
        return new java.awt.geom.Area(path);
    }
    private void combinePolygon(){
        String name=value();
        var choices=sheet.paths().stream().filter(p->!p.id().equals(vector.id())&&p.name().equalsIgnoreCase(name)).toList();
        if(choices.size()!=1||!isClosed(vector.type())||!isClosed(choices.getFirst().type())){
            message="Enter another closed shape name";return;
        }
        var shape=polygon(vector.points());
        var operand=polygon(choices.getFirst().points());
        switch(combine){
            case 1 -> shape.add(operand);
            case 2 -> shape.subtract(operand);
            case 3 -> shape.intersect(operand);
            default -> {message="Choose Add, Subtract or Intersect in Tools";return;}
        }
        var parts=net.oceancanvas.v2.PlanRegions.parts(shape);
        if(parts.isEmpty()){message="Empty result";return;}
        for(var part:parts)if(polygon(part).isEmpty())throw new IllegalArgumentException();
        if(parts.size()==1){points(parts.getFirst());selected.clear();focus=-1;return;}
        String key=revision+combine+PlanChannel.JSON.toJson(vector)+parts;
        if(!key.equals(pendingParts)){
            pendingParts=key;
            message="Click Polygon op again to save "+parts.size()+" new parts and keep both originals";
            return;
        }
        pendingParts="";
        var batch=new ArrayList<PlanningObject>();
        for(var part:parts){
            var json=PlanChannel.JSON.toJsonTree(vector).getAsJsonObject();
            json.addProperty("id",id("v"));
            json.addProperty("name",vector.name().substring(0,Math.min(39,vector.name().length()))+" #"+(batch.size()+1));
            json.addProperty("guideData","");
            json.addProperty("parentId",batch.isEmpty()?"":batch.getFirst().id());
            json.add("points",PlanChannel.JSON.toJsonTree(part));
            json.add("elevationProfile",new com.google.gson.JsonArray());
            batch.add(PlanChannel.JSON.fromJson(json,PlanningObject.class));
        }
        request("parts",PlanChannel.JSON.toJson(batch));
    }
    private String pendingParts="";
    private void group(){
        String name=value();
        var choices=sheet.paths().stream().filter(p->p.name().equalsIgnoreCase(name)&&!p.id().equals(vector.id())).toList();
        if(!name.isEmpty()&&choices.size()!=1)throw new IllegalArgumentException();
        update("parentId",name.isEmpty()?"":choices.getFirst().id());
    }
    private void tools(GuiGraphicsExtractor g,boolean edit){
        if(tab==7){
            wide(g,0,"Preview scale %",()->ghostScale=number(1,1000)/100.);
            wide(g,1,"Cursor square (m)",()->stampSize=number(1,2048));
            wide(g,2,"Stamp center (m)",writable?this::stamp:null);
            pair(g,3,"Clear",()->{ghostScale=0;stampSize=0;},"Apply scale",edit&&ghostScale>0&&!vector.points().isEmpty()?()->{
                var p=vector.points().getFirst();
                points(OceanCanvasGeometry.scale(vector.points(),ghostScale,ghostScale,p.x(),p.z()));
                ghostScale=0;tab=0;
            }:null);
            wide(g,4,"Back to Study",()->tab=4);
            return;
        }
        if(tab==5){
            wide(g,0,"Tool: "+TOOLS[tool],()->{tool=(tool+1)%TOOLS.length;trace.clear();});
            pair(g,1,COMBINE[combine],()->combine=(combine+1)%4,"Move",edit&&!selected.isEmpty()?this::movePicked:null);
            pair(g,2,"Bezier",edit?()->{var a=nums(2);handle(a[0],a[1]);}:null,"Taper",edit?()->{var a=nums(2);instruction("VARWIDTH","VARWIDTH="+a[0]+","+a[1]);}:null);
            pair(g,3,"Y / Solid",edit?()->{var a=nums(2);instruction("CLIFF_Y","CLIFF_Y="+a[0]+","+a[1]);}:null,"Buffer",edit?()->points(OceanCanvasGeometry.radialOffset(vector.points(),number(-512,512))):null);
            pair(g,4,"Parent",edit?this::group:null,solo?"Show all":"Solo",()->solo=!solo);
            pair(g,5,"Undo",edit&&!undo.isEmpty()?()->{vector=undo.removeLast();focus=-1;selected.clear();}:null,"Save",edit?()->save(false):null);
            wide(g,6,"Study settings",()->tab=6);
            wide(g,7,"Back to draw",()->tab=0);
        }else{
            wide(g,0,"Layer opacity %",()->alpha=number(5,100)*255/100);
            pair(g,1,"Clear picks",()->{selected.clear();message="Selection cleared";},"Polygon op",edit?this::combinePolygon:null);
            wide(g,2,"Clear guide settings",edit?()->update("guideData",""):null);
            wide(g,3,"Show parent",vector!=null&&!vector.parentId().isEmpty()?()->{
                vector=sheet.paths().stream().filter(p->p.id().equals(vector.parentId())).findFirst().orElseThrow();
                undo.clear();selected.clear();focus=-1;selected.clear();
            }:null);
            wide(g,4,"Check geometry",vector==null?null:()->{
                var pts=vector.points();
                int count=0;
                for(int i=1;i<pts.size();i++)if(pts.get(i-1).equals(pts.get(i)))count++;
                message=count+" zero lengths / "+crossings(pts,isClosed(vector.type()))+" crossings / "+Math.round(OceanCanvasGeometry.length(pts,false)/4.3)+" s walk";
            });
            wide(g,5,"Use current height",()->fixed=minecraft.player.getBlockY());
            wide(g,6,"Study map",()->tab=4);
            wide(g,7,"Drawing tools",()->tab=5);
        }
    }
    private void drawTrace(GuiGraphicsExtractor g){
        for(int i=1;i<trace.size();i++){
            Point a=trace.get(i-1),b=trace.get(i);
            line(g,x(a.x()),y(a.z()),x(b.x()),y(b.z()),MINT,0);
        }
        if(tab==5&&tool==4&&vector!=null){
            var handles=parseBezierHandles(vector.guideData());
            handles.forEach((i,h)->{
                if(i<0||i>=vector.points().size())return;
                var pt=vector.points().get(i);
                int u=x(pt.x()+h[0]),v=y(pt.z()+h[1]),a=x(pt.x()+h[2]),b=y(pt.z()+h[3]);
                line(g,u,v,a,b,MINT,0);
                g.fill(u-2,v-2,u+3,v+3,MINT);g.fill(a-2,b-2,a+3,b+3,MINT);
            });
        }
    }
    @Override public boolean mouseReleased(MouseButtonEvent e){
        drag=-1;
        if(start!=null && tab==5 && vector!=null && !vector.locked() && writable&&!waiting){
            try{
                if(tool==2)selectTrace();
                else if(tool==3 && trace.size()==5){
                    points(new ArrayList<>(trace.subList(0,4)));update("type","FREEFORM_AREA");
                }
            }catch(RuntimeException ex){message="Invalid geometry";}
        }
        start=null;trace.clear();
        return super.mouseReleased(e);
    }
    private Point snapped(int x,int y,int ignore){
        int a=(int)Math.round(wx(x)/(double)snap)*snap,b=(int)Math.round(wz(y)/(double)snap)*snap;
        double best=6;
        for(var v:sheet.paths()){
            if(!v.visible()||v.id().equals(vector.id()))continue;
            for(var pt:v.points()){
                double d=Math.hypot(x(pt.x())-x,y(pt.z())-y);
                if(d<best){best=d;a=pt.x();b=pt.z();}
            }
        }
        if(best==6){
            int u=(int)Math.round(a/512.)*512,v=(int)Math.round(b/512.)*512;
            if(Math.abs(u-a)*scale<3)a=u;
            if(Math.abs(v-b)*scale<3)b=v;
        }
        return new Point(Math.clamp(a,-10000,10000),Math.clamp(b,-10000,10000));
    }
    @Override public boolean mouseClicked(MouseButtonEvent event,boolean twice){
        int x=(int)event.x(),y=(int)event.y();drag=-1;
        try{
            if(event.button()==0)for(var b:buttons)if(x>=b.x&&x<b.x+b.w&&y>=b.y&&y<b.y+16){
                if(!waiting){if(delete&&b.y()!=178)delete=false;b.fn.run();}return true;
            }
            if(!map(x,y))return super.mouseClicked(event,twice);
            setFocused(null);delete=false;
            if(event.button()!=0||waiting)return true;
            if(tab==2 && registering){tie(x,y);return true;}
            if(tab==5&&writable&&vector!=null&&!vector.locked()&&tool!=0){
                start=snapped(x,y,-1);trace.clear();trace.add(start);
                if(tool==1){var pts=new ArrayList<>(vector.points());pts.add(start);points(pts);}
                if(tool==4){
                    for(int i=0;i<vector.points().size();i++){
                        var a=vector.points().get(i);
                        if(Math.hypot(x(a.x())-x,y(a.z())-y)<6)focus=i;
                    }
                }
                if(tool==6 && vector.points().size()>=2){
                    var a=vector.points().getFirst();var b=vector.points().getLast();
                    String key=Math.hypot(x(a.x())-x,y(a.z())-y)<=Math.hypot(x(b.x())-x,y(b.z())-y)?"START":"END";
                    if(!value().matches("[a-zA-Z0-9_-]{0,24}"))throw new IllegalArgumentException();
                    instruction(key,value().isEmpty()?"":key+"="+value());
                    message=key+(value().isEmpty()?" detached":" joins "+value())+". Save to apply.";
                }
                if(tool==5 && vector.points().size()>=2){
                    var pts=new ArrayList<>(vector.points());
                    if(pts.getFirst().equals(pts.getLast()))pts.removeLast();else pts.add(pts.getFirst());
                    points(pts);
                }
                return true;
            }
            if(tab>1 && tab!=5)return true;
            if(vector!=null)for(int i=0;i<vector.points().size();i++){
                var p=vector.points().get(i);
                if(Math.hypot(x(p.x())-x,y(p.z())-y)<6){
                    focus=i;
                    if(writable&&!vector.locked())drag=i;
                    message="Vertex "+(i+1)+" at "+p.x()+" "+p.z();return true;
                }
            }
            if(!writable)return true;
            if(vector==null)fresh();
            if(vector.locked())return true;
            var pts=new ArrayList<>(vector.points());pts.add(snapped(x,y,-1));points(pts);focus=pts.size()-1;
        }catch(Exception e){message="Check values, limits and selection";}
        return true;
    }
    @Override public boolean mouseDragged(MouseButtonEvent e,double dx,double dy){
        if(!map(e.x(),e.y()))return super.mouseDragged(e,dx,dy);
        if(e.button()==1&&tab==2&&registering&&pickPixel){offsetX+=dx;offsetZ+=dy;return true;}
        if(e.button()==1){cx=Math.clamp(cx-dx/scale,-10000.,10000.);cz=Math.clamp(cz-dy/scale,-10000.,10000.);return true;}
        if(start!=null&&tab==5&&vector!=null&&!vector.locked()&&writable&&!waiting){
            var q=snapped((int)e.x(),(int)e.y(),-1);
            if(tool==1&&vector.points().size()<512){
                var last=vector.points().getLast();
                if(Math.hypot(q.x()-last.x(),q.z()-last.z())*scale>=5){
                    var pts=new ArrayList<>(vector.points());pts.add(q);points(pts);
                }
            }else if(tool==2 && trace.size()<2048)trace.add(q);
            else if(tool==3){
                trace.clear();
                trace.addAll(List.of(start,new Point(q.x(),start.z()),q,new Point(start.x(),q.z()),start));
            }else if(tool==4&&focus>=0&&focus<vector.points().size()){
                Point p=vector.points().get(focus);
                handle(Math.clamp(q.x()-p.x(),-10000,10000),Math.clamp(q.z()-p.z(),-10000,10000));
            }
            return true;
        }
        if(drag>=0 && e.button()==0 && writable&&!waiting && vector!=null && !vector.locked() && drag<vector.points().size()){
            var pts=new ArrayList<>(vector.points());
            boolean joined=pts.size()>2&&pts.getFirst().equals(pts.getLast());
            pts.set(drag,snapped((int)e.x(),(int)e.y(),drag));
            if(joined&&(drag==0||drag==pts.size()-1))pts.set(drag==0?pts.size()-1:0,pts.get(drag));
            points(pts);
        }
        return true;
    }
    @Override public boolean mouseScrolled(double x,double y,double h,double v){
        if(!map(x,y))return false;
        if(tab==2&&registering&&pickPixel){
            double last=magnify;magnify=Math.clamp(last*Math.pow(1.35,v),1.,32.);
            offsetX=(x-panel()/2)*(1-magnify/last)+offsetX*magnify/last;
            offsetZ=(y-height/2)*(1-magnify/last)+offsetZ*magnify/last;
            if(magnify==1)offsetX=offsetZ=0;
            return true;
        }
        double old=scale;scale=Math.clamp(old*Math.pow(1.35,v),.005,16.);
        cx=Math.clamp(cx+(x-panel()/2)*(1/old-1/scale),-10000.,10000.);
        cz=Math.clamp(cz+(y-height/2)*(1/old-1/scale),-10000.,10000.);
        return true;
    }
}