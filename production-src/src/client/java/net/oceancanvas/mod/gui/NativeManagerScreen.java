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
    private String lockToken="";
    private boolean precise=true;
    private int chunkCount;
    private final BitSet proposedLocks=new BitSet();
    private int mouseX,mouseY;
    private final List<Hit> hits=new ArrayList<>();
    private record Hit(int x,int y,int w,Runnable run){}
    private final Screen parent;
    private final BitSet selection=new BitSet();
    private String[] zones,health;
    private String approved="";
    private boolean administrator;
    private int scanMode,algebra;
    private final BitSet memory=new BitSet();
    private static final String[] SETS={"Union","Subtract","Intersect"};
    private void combineRegions(){
        switch(algebra){
            case 0 -> selection.or(memory);
            case 1 -> selection.andNot(memory);
            case 2 -> selection.and(memory);
        }
        anchor=selected=selection.nextSetBit(0);confirmation=null;tab(0);
    }
    private static final String[] SCANS={"nearby","chunk","selection","all","stored","deep","deep area","cancel"};
    private void scan(){
        if(scanMode==2||scanMode==6){
            ClientPlayNetworking.send(new ManagerNetwork.Edit(data.revision(),scanMode==6?"deep":"scan","",selection.toByteArray()));
        }else send("health scan "+SCANS[scanMode]);
    }
    private net.minecraft.client.gui.components.EditBox studioInput,canvasName;
    private String studioRequest="",studioToken="";
    private net.minecraft.client.gui.components.EditBox anchorBox;
    private int anchor=-1,page;
    private String action="", pendingName="";
    private net.minecraft.client.gui.components.EditBox name,coords;
    public NativeManagerScreen(Screen parent){
        super(Component.literal("OceanCanvas Control Center"));
        this.parent=parent;
    }
    @Override protected void init(){
        String old=name==null?"":name.getValue();
        name=addRenderableWidget(new net.minecraft.client.gui.components.EditBox(font,width-130,69,119,16,Component.literal("Zone name")));
        name.setMaxLength(16);
        name.setValue(old);
        name.setResponder(v->confirmation=null);
        name.setVisible(page==1);
        String prior=coords==null?"":coords.getValue();
        coords=addRenderableWidget(new net.minecraft.client.gui.components.EditBox(font,width-130,128,119,16,Component.literal("Region X Z or X Z X Z")));
        coords.setMaxLength(20);
        coords.setValue(prior);
        coords.setVisible(page==3);
        String saved=anchorBox==null?"":anchorBox.getValue();
        anchorBox=addRenderableWidget(new net.minecraft.client.gui.components.EditBox(font,width-130,68,119,16,Component.literal("Structure block X Y Z")));
        anchorBox.setMaxLength(22);
        anchorBox.setValue(saved);
        anchorBox.setResponder(v->approved="");
        anchorBox.setVisible(page==5);
        String studioText=studioInput==null?"":studioInput.getValue();
        studioInput=addRenderableWidget(new net.minecraft.client.gui.components.EditBox(font,10,67,width-20,16,Component.literal("Studio arguments")));
        studioInput.setMaxLength(100);
        studioInput.setValue(studioText);
        studioInput.setResponder(v->{studioToken="";studioRequest="";});
        studioInput.setVisible(page==7);
        String target=canvasName==null?"":canvasName.getValue();
        canvasName=addRenderableWidget(new net.minecraft.client.gui.components.EditBox(font,78,6,Math.min(155,width-221),16,Component.literal("Dimension name, blank for Studio")));
        canvasName.setMaxLength(32);
        canvasName.setValue(target);
        canvasName.setResponder(v->{studioRequest=studioToken="";note="Select status to inspect this dimension";});
        canvasName.setVisible(page==7);
        if(data==null)send("refresh");
    }
    @Override public void onClose(){minecraft.gui.setScreen(parent);}
    public static void register(){
        net.oceancanvas.mod.planning.NativePlans.register();
        ProjectScreen.register();
        var key=KeyMappingHelper.registerKeyMapping(new KeyMapping("key.oceancanvas.ui",
            InputConstants.Type.KEYBOARD,InputConstants.KEY_M,KeyMapping.Category.register(
            Identifier.fromNamespaceAndPath("oceancanvas","main"))));
        ClientPlayNetworking.registerGlobalReceiver(ManagerNetwork.TYPE,(p,ctx)->ctx.client().execute(()->{
            var mc=ctx.client();
            if(mc.player==null || p.width()<32 || p.width()>20000 || p.width()%2!=0)return;
            int side=2*((p.width()+1023)/1024);
            if(p.zones().split(",",-1).length!=side*side || p.grid().length()!=side*side || !p.grid().matches("[ELVCP]+"))return;
            if(mc.gui.screen() instanceof NativeManagerScreen screen)screen.receive(p);
            else if(p.open()){
                var screen=new NativeManagerScreen(null);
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
        if(data!=null && data.width()!=p.width()){resetView();selection.clear();memory.clear();selected=anchor=-1;}
        if(confirmation!=null && !confirmation.equals(p.revision()))confirmation=null;
        if(!p.message().isEmpty()){
            note=p.message();
            if(page==7){
                int token=note.lastIndexOf("Confirm ");
                studioToken=token<0?"":note.substring(token+8);
                if(!studioToken.matches("[a-f0-9]{32}"))studioToken="";
            }
        }
        String[] fields=p.health().split("[|]",-1);
        if(fields.length!=16 || fields[0].length()!=p.grid().length())return;
        if(data!=null && !p.revision().equals(data.revision())){
            lockToken="";proposedLocks.clear();
        }
        if(page==8 && p.message().matches(precise?"Precise [0-9]{1,7} [a-f0-9]{32}":"Safeguards [a-f0-9]{32}")){
            proposedLocks.clear();
            for(int i=0;i<fields[0].length();i++)if(fields[0].charAt(i)=='P')proposedLocks.set(i);
            lockToken=p.message().substring(p.message().lastIndexOf(' ')+1);
            if(precise)chunkCount=Integer.parseInt(p.message().split(" ")[1]);
            note="Review purple cells. Only locks will be added.";
        }
        health=fields;
        administrator=p.operator() || fields[1].equals("READ ONLY") && fields[13].startsWith("Admin ");
        if(!p.message().isEmpty() && p.message().equals("Review preview") && page==5)approved=health[11];
        zones=p.zones().split(",",-1);
        data=p;
    }

    private void studio(String action,boolean args){
        studioToken="";
        String target=canvasName.getValue().trim();
        if(!target.isEmpty()&&!target.matches("[a-z][a-z0-9_]{0,31}")){note="Invalid dimension name";return;}
        studioRequest=(target.isEmpty()?"workflow studio ":"workflow dimension "+target+" ")+action+(args?" "+studioInput.getValue().trim():"");
        note="Waiting for Studio";
        send(studioRequest);
    }
    private void send(String command) {
        if(minecraft.getConnection()!=null && minecraft.player!=null)minecraft.getConnection().sendCommand("oceancanvas manager "+command);
    }
    @Override public void tick(){
        if(++ticks%60==0 && minecraft.player!=null)send("refresh");
    }
    @Override public boolean isPauseScreen(){return false;}
    private int side(){return 2*((data.width()+1023)/1024);}
    private int span,originX,originZ;
    private int visible(){return span==0?side():span;}
    private int cell(){return Math.max(1,Math.min(width-159,height-64)/visible());}
    private void resetView(){span=originX=originZ=0;}
    @Override public boolean mouseScrolled(double x,double y,double horizontal,double vertical){
        if(data==null || vertical==0)return false;
        int target=at((int)x,(int)y);
        if(target<0)return false;
        span=Math.min(side(),vertical>0?Math.max(4,visible()/2):visible()*2);
        originX=Math.clamp(target%side()-span/2,0,side()-span);
        originZ=Math.clamp(target/side()-span/2,0,side()-span);
        return true;
    }
    private int left(){return (width-139-cell()*visible())/2;}
    private int top(){return (height-cell()*visible())/2+3;}
    private int at(int mx,int my){
        int x=Math.floorDiv(mx-left(),cell()), z=Math.floorDiv(my-top(),cell());
        return x<0 || x>=visible() || z<0 || z>=visible() ? -1 : x+originX+(z+originZ)*side();
    }
    private int rx(int i){return i%side()-side()/2;}
    private int rz(int i){return i/side()-side()/2;}
    private void label(GuiGraphicsExtractor g,String s,int x,int y,int w,int color){
        g.text(font,Component.literal(font.plainSubstrByWidth(s,Math.max(1,w))),x,y,color,false);
    }
    private void button(GuiGraphicsExtractor g,int x,int y,String name,Runnable run){
        boolean hover=mouseX>=x && mouseX<x+123 && mouseY>=y && mouseY<y+17;
        g.fill(x,y,x+123,y+17,run==null?0xff243949:name.startsWith("Confirm")?0xff954713:hover?0xff258a96:0xff176574);
        label(g,name,x+6,y+5,113,run==null?0xff90a6b0:0xffffffff);
        if(run!=null)hits.add(new Hit(x,y,123,run));
    }
    private void edit(String op){
        if(!data.operator() || selection.isEmpty() || !data.status().startsWith("COMPLETE"))return;
        String zone=op.equals("assign")?name.getValue():"";
        if(!zone.matches("[!A-Za-z0-9_/-]*")){note="Invalid zone name";return;}
        if(op.equals("unlock")&&selection.stream().anyMatch(j->zones[j].startsWith("!"))){
            note="Remove archive assignment first. Locks remain until unlocked.";return;
        }
        if(!data.revision().equals(confirmation)||!action.equals(op)||!zone.equals(pendingName)){
            confirmation=data.revision();action=op;pendingName=zone;return;
        }
        ClientPlayNetworking.send(new ManagerNetwork.Edit(confirmation,op,zone,selection.toByteArray()));
        confirmation=null;
        note="Waiting for server";
    }
    private void select(int target,boolean toggle,boolean range){
        confirmation=null;note="";
        if(range && anchor>=0){
            selection.clear();
            for(int i=0;i<data.grid().length();i++)
                if(rx(i)>=Math.min(rx(anchor),rx(target)) && rx(i)<=Math.max(rx(anchor),rx(target))
                    && rz(i)>=Math.min(rz(anchor),rz(target)) && rz(i)<=Math.max(rz(anchor),rz(target)))selection.set(i);
        }else{
            if(!toggle)selection.clear();
            selection.flip(target);anchor=target;
        }
        selected=selection.get(target)?target:selection.nextSetBit(0);
        if(selected>=0 && !zones[selected].isEmpty())name.setValue(zones[selected]);
    }
    private void locate(){
        try{
            String[] items=coords.getValue().trim().split("[ ,]+");
            if(items.length!=2 && items.length!=4)throw new IllegalArgumentException();
            int[] corners=new int[items.length/2];
            for(int k=0;k<corners.length;k++){
                int x=Integer.parseInt(items[2*k]),z=Integer.parseInt(items[2*k+1]),half=side()/2;
                if(x< -half||x>=half||z< -half||z>=half)throw new IllegalArgumentException();
                corners[k]=x+half+(z+half)*side();
            }
            resetView();
            select(corners[0],false,false);
            if(corners.length==2)select(corners[1],false,true);
            tab(0);
        }catch(IllegalArgumentException ex){note="Enter one or two region pairs inside the map.";}
    }
    private void tab(int i){
        studioInput.setVisible(i==7);canvasName.setVisible(i==7);studioToken=studioRequest="";
        proposedLocks.clear();lockToken="";
        page=i;confirmation=null;note="";name.setVisible(i==1);coords.setVisible(i==3);anchorBox.setVisible(i==5);approved="";setFocused(null);
    }
    private void pick(java.util.function.IntPredicate test){
        resetView();
        selection.clear();
        for(int i=0;i<zones.length;i++)if(test.test(i))selection.set(i);
        selected=anchor=selection.nextSetBit(0); confirmation=null;note="";
    }
    private void tool(GuiGraphicsExtractor g,int x,int y,String title,String op,boolean enabled){
        button(g,x,y,confirmation!=null && action.equals(op)?"Confirm "+op:title,
            enabled && data.operator() && !selection.isEmpty() && data.status().startsWith("COMPLETE")?()->edit(op):null);
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g){
        int mx=g.mouseX(),my=g.mouseY();float delta=minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        hits.clear();mouseX=mx;mouseY=my;
        int white=0xfff0faff, muted=0xffb3cbd6, mint=0xff64edce,x=width-132;
        g.fill(0,0,width,height,0xfa081b2a);
        g.fill(0,0,width,31,0xff102d40);
        g.fill(x-5,32,width,height-25,0xff10283b);
        if(page==7&&data!=null){
            label(g,canvasName.getValue().isBlank()?"Studio":"Dimension",10,9,65,mint);
            button(g,width-134,5,"Overworld",()->tab(2));
            label(g,"Protect / unlock: region X Z    Expand: west north east south",10,34,width-20,white);
            label(g,"Recovery: archive name and chunk X Z X Z",10,48,width-20,muted);
            String[] actions={"status","pause","resume","pregen","protect","unlock","expand","recover","entities"};
            int step=(width-20)/3;
            for(int i=0;i<actions.length;i++){
                String action=actions[i];
                int l=10+i%3*step,t=91+i/3*20;
                g.fill(l,t,l+step-4,t+17,0xff176574);
                label(g,action,l+5,t+5,step-10,white);
                if(data.operator())hits.add(new Hit(l,t,step-4,()->studio(action,!java.util.Set.of("status","pause","resume","pregen").contains(action))));
            }
            button(g,10,153,"Confirm action",studioToken.isEmpty()||studioRequest.isEmpty()?null:()->{
                send(studioRequest+" "+studioToken);studioToken="";studioRequest="";
            });
            button(g,145,153,"List locks",()->studio("locks",false));
            String result=note.split("Confirm ")[0];
            for(int y=177;!result.isEmpty()&&y<height-8;y+=11){
                String part=font.plainSubstrByWidth(result,width-22);
                label(g,part,10,y,width-20,mint);result=result.substring(part.length());
            }
            super.extractRenderState(g);
            return;
        }
        label(g,"OCEANCANVAS",9,5,81,mint);
        if(data!=null){
            int start=width>=392?94:Math.max(1,width-310);
            if(width<392)g.fill(1,1,98,16,0xff102d40);
            g.fill(start,1,start+75,15,0xff166282);
            g.fill(start+79,1,start+153,15,0xff18635f);
            label(g,"Projects",start+92,4,60,white);
            hits.add(new Hit(start+79,0,74,()->minecraft.gui.setScreen(new ProjectScreen(this))));
            label(g,"Planning",start+13,4,60,white);
            hits.add(new Hit(start,0,75,()->minecraft.gui.setScreen(new PlanningScreen(this,data.width()))));
        }
        label(g,"Close  x",width-53,5,52,white);
        hits.add(new Hit(width-58,0,58,this::onClose));
        if(data==null){
            label(g,"Connect to an OceanCanvas 1.6 server to open the map.",10,44,width-20,white);
            button(g,x,89,"Back",this::onClose);return;
        }
        String[] status=data.status().split(" ");
        String summary=page==2?data.status():status[0]+"   "+(status.length>1?status[1]:"")+" chunks   /   "+data.width()+" blocks   /   "+(data.operator()?"Operator":"View only");
        label(g,summary,9,18,width-15,muted);
        if(width>580)label(g,"N  /  "+visible()+"x"+visible()+"  /  Scroll: zoom",width-325,5,158,muted);
        g.fill(width-141,1,width-61,15,(page==4||page==5)?0xff24648a:0xff167465);
        label(g,(page==4||page==5)?"Region map":"World Health",width-137,4,74,white);
        hits.add(new Hit(width-141,0,80,()->tab((page==4||page==5)?0:4)));
        int hover=at(mx,my);
        for(int i=0;i<zones.length;i++){
            int col=i%side()-originX,row=i/side()-originZ;
            if(col<0 || row<0 || col>=visible() || row>=visible())continue;
            int l=left()+col*cell(),t=top()+row*cell();
            int color=switch(data.grid().charAt(i)){
                case 'P'->0xffddaa42;case 'L'->0xffcf7927; case 'V'->0xff309269; case 'E'->0xff5b7285; default->0xff186f96;
            };
            if(page==1 && !zones[i].isEmpty())color=0xff404040 | (zones[i].hashCode()*265443576 & 0x009f9f9f);
            if((page==4||page==5))color=switch(health[0].charAt(i)){
                case 'R'->0xffc45343;case 'G'->0xff15866e;default->0xff354857;};
            if(page==8 && proposedLocks.get(i))color=0xffb163ed;
            int len=Math.max(1,cell()-1);
            g.fill(l,t,l+len,t+len,color);
            if(page!=8 && selection.get(i))g.fill(l,t,l+len,t+len,0x4851f0dc);
            if(page==1 && data.grid().charAt(i)=='L')g.fill(l,t,l+len,t+Math.min(3,len),0xffcf7927);
            if(selection.get(i)||i==hover){
                int c=selection.get(i)?white:mint;
                g.fill(l,t,l+len,t+1,c);g.fill(l,t,l+1,t+len,c);
                g.fill(l,t+len-1,l+len,t+len,c);g.fill(l+len-1,t,l+len,t+len,c);
            }
            if(minecraft.player!=null && minecraft.player.level().dimension()==net.minecraft.world.level.Level.OVERWORLD
                && minecraft.player.getBlockX()>>9==rx(i) && minecraft.player.getBlockZ()>>9==rz(i)){
                int px=l+len/2,pz=t+len/2;
                g.fill(px-1,pz-1,px+2,pz+2,mint);
            }
            if(cell()>34){
                label(g,rx(i)+","+rz(i),l+3,t+4,len-4,white);
                if(!zones[i].isEmpty())label(g,zones[i],l+3,t+16,len-5,white);
            }
        }
        int i=hover>=0?hover:selected,n=selection.cardinality();
        int locked=(int)selection.stream().filter(j->data.grid().charAt(j)=='L').count();
        if(page<4)label(g,n+" sel / "+locked+" locked",x,36,125,mint);
        if(page<4)label(g,i<0?"Pick a region":"R "+rx(i)+", "+rz(i)+"  "+switch(data.grid().charAt(i)){
            case 'P'->"Chunk locks";case 'L'->"Protected";case 'V'->"Vanilla";case 'E'->"Edge";default->"Canvas";
        },x,49,125,white);
        if(page==0){
            if(i>=0){
                label(g,"X "+rx(i)*512+" to "+(rx(i)*512+511),x,62,125,muted);
                label(g,"Z "+rz(i)*512+" to "+(rz(i)*512+511),x,74,125,muted);
            }
            tool(g,x,89,"Protect","protect",locked<n);
            tool(g,x,109,"Unlock","unlock",locked>0);
            button(g,x,129,"Select all",()->pick(j->true));
            button(g,x,149,"Inspector / Go to",()->tab(3));
            button(g,x,169,"Zones",()->tab(1));
            button(g,x,189,"Generation",()->tab(2));
        }else if(page==1){
            String zone=name.getValue();
            label(g,i<0?"Zone name":"Zone: "+(zones[i].isEmpty()?"none":zones[i]),x,59,125,muted);
            tool(g,x,89,"Assign zone","assign",!zone.isEmpty());
            tool(g,x,109,"Remove from zone","clear",n>0);
            button(g,x,129,"Select folder",zone.isEmpty()?null:()->{pick(j->zones[j].equals(zone)||zones[j].startsWith(zone+"/"));tab(0);});
            button(g,x,149,"Unassigned",()->{pick(j->zones[j].isEmpty());tab(0);});
            button(g,x,169,"Next zone",()->{
                var names=new TreeSet<>(Arrays.asList(zones));
                names.remove("");
                if(names.isEmpty()){note="No zones saved";return;}
                String next=names.higher(name.getValue());
                name.setValue(next==null?names.first():next);
                pick(j->zones[j].equals(name.getValue()));
            });
            button(g,x,189,"Back to regions",()->tab(0));
        }else if(page==6){
            label(g,"Marked "+memory.cardinality()+" / current "+n,x,30,125,white);
            button(g,x,48,"Legacy locks",data.operator()?()->{tab(8);resetView();}:null);
            button(g,x,69,"Mark selection",()->{memory.clear();memory.or(selection);tab(0);});
            button(g,x,89,SETS[algebra]+" marked",()->algebra=(algebra+1)%3);
            button(g,x,109,"Apply set operation",memory.isEmpty()?null:this::combineRegions);
            button(g,x,129,"Select protected",()->{pick(j->data.grid().charAt(j)=='L');tab(0);});
            button(g,x,149,"Select archives",()->{pick(j->zones[j].startsWith("!"));tab(0);});
            button(g,x,169,"Explain selected",selected<0?null:()->{
                String z=zones[selected];
                note="Region "+rx(selected)+","+rz(selected)+" / "+(z.startsWith("!")?"Inherited archive lock "+z:
                    (data.grid().charAt(selected)=='L'?"Direct lock":"No lock")+" / "+(z.isEmpty()?"Unassigned":z));
            });
            button(g,x,189,"Back to regions",()->tab(0));
        }else if(page==9){
            label(g,"Overnight check",x,35,125,mint);
            label(g,"After generation",x,51,125,white);
            label(g,"1. Save world",x,64,125,muted);
            label(g,"2. Deep scan",x,77,125,muted);
            label(g,"3. Write report",x,90,125,muted);
            button(g,x,106,"Queue once",data.operator()?()->send("workflow overnight queue"):null);
            button(g,x,126,"Status / report",administrator?()->send("workflow overnight status"):null);
            button(g,x,146,"Cancel queued",administrator?()->send("workflow overnight cancel"):null);
            button(g,x,187,"Back",()->tab(2));
        }else if(page==8){
            label(g,"Legacy protections",x,35,125,mint);
            label(g,precise?(lockToken.isEmpty()?0:chunkCount)+" new chunk locks":proposedLocks.cardinality()+" new region locks",x,51,125,white);
            button(g,x,66,precise?"Mode: 16 x 16":"Mode: 512 x 512",()->{precise=!precise;lockToken="";proposedLocks.clear();note="Preview required";});
            label(g,"No terrain edits",x,90,125,muted);
            if(i>=0)label(g,"Region "+rx(i)+", "+rz(i),x,104,125,white);
            button(g,x,124,"Preview locks",data.operator()?()->{
                lockToken="";proposedLocks.clear();note="Checking saved protections";
                send(precise?"workflow safeguards precise map":"workflow safeguards map");
            }:null);
            button(g,x,145,"Confirm locks",data.operator()&&!lockToken.isEmpty()&&!proposedLocks.isEmpty()?()->{
                String token=lockToken;lockToken="";proposedLocks.clear();
                send((precise?"workflow safeguards precise confirm ":"workflow safeguards confirm ")+token);
            }:null);
            button(g,x,187,"Back to tools",()->tab(6));
        }else if(page==4){
            label(g,health[1],x,36,125,health[1].equals("READ ONLY")?0xffff977a:mint);
            label(g,health[3],x,48,125,white);
            label(g,health[4],x,60,125,muted);
            label(g,health[12],x,72,125,muted);
            label(g,health[5],x,84,125,white);
            label(g,health[7],x,96,125,white);
            button(g,x,103,"Scope: "+SCANS[scanMode],()->scanMode=(scanMode+1)%SCANS.length);
            button(g,x,124,"Scan "+SCANS[scanMode],administrator && data.status().startsWith("COMPLETE")?this::scan:null);
            button(g,x,145,"Export diagnostics",administrator?()->send("health export"):null);
            button(g,x,166,"Recovery",()->tab(5));
            button(g,x,187,"Back to map",()->tab(0));
        }else if(page==5){
            label(g,"Recovery",x,36,125,mint);
            label(g,"Block X Y Z",x,54,125,white);
            boolean can=data.operator() && data.status().startsWith("COMPLETE");
            button(g,x,89,"Preview structure",can?()->{
                approved="";
                if(anchorBox.getValue().matches("[-0-9, ]+"))send("health structure "+anchorBox.getValue());
                else note="Enter block X Y Z";
            }:null);
            button(g,x,109,"Preview seals",can?()->{approved="";send("health seals");}:null);
            boolean preview=can && !approved.isEmpty() && approved.equals(health[11]);
            label(g,preview?health[10]:health[9],x,132,125,white);
            String token=approved;
            button(g,x,147,"Confirm repair",preview?()->{approved="";send("health confirm "+token);}:null);
            label(g,"Preview lasts 120s",x,170,125,muted);
            button(g,x,187,"World Health",()->tab(4));
        }else if(page==3){
            if(i>=0){
                int half=data.width()/2;
                label(g,"Zone: "+(zones[i].isEmpty()?"none":zones[i]),x,61,123,white);
                label(g,"Canvas footprint",x,74,123,mint);
                label(g,"X "+Math.max(-half,rx(i)*512)+" to "+Math.min(half-1,rx(i)*512+511),x,86,123,muted);
                label(g,"Z "+Math.max(-half,rz(i)*512)+" to "+Math.min(half-1,rz(i)*512+511),x,98,123,muted);
            }
            label(g,"Region X Z [X Z]",x,114,123,white);
            button(g,x,149,"Select coordinates",this::locate);
            button(g,x,169,"Selection tools",()->tab(6));
            button(g,x,189,"Back to regions",()->tab(0));
        }else{
            boolean paused=data.status().startsWith("PAUSED");
            label(g,data.width()+" extent / "+(data.operator()?"Admin":"View"),x,63,124,white);
            int rules=0;
            for(String part:data.status().split(" "))if(part.matches("rules=[0-7]"))rules=part.charAt(6)-'0';
            label(g,"Vegetation  "+((rules&1)!=0?"On":"Off"),x,78,124,muted);
            label(g,"Monuments  "+((rules&2)==0?"On":"Off"),x,90,124,muted);
            label(g,"Shipwrecks  "+((rules&4)==0?"On":"Off"),x,102,124,muted);
            button(g,x,119,paused?"Resume":"Pause",data.operator() && (paused||data.status().startsWith("RUNNING"))
                ? ()->send(paused?"resume":"pause"):null);
            button(g,x,139,"Studio dimension",data.operator()?()->{tab(7);canvasName.setValue("");studio("status",false);}:null);
            button(g,x,159,"Overnight check",administrator?()->{tab(9);send("workflow overnight status");}:null);
            label(g,health[15],x,178,124,muted);
            button(g,x,189,"Back to regions",()->tab(0));
        }
        if((page==4||page==5)){
            label(g,page==4?(health[3].startsWith("Stored")?"Saved chunks":"Loaded only")+"   Green sampled   Red flagged   Trend "+health[8]:"Use a trusted backup. Existing solids and inventories stay.",9,height-23,width-18,muted);
            label(g,page==4 && !health[6].isEmpty() && !note.startsWith("Saved")?health[6]:
                note.isEmpty()?health[13]+" / "+health[2]:note,9,height-11,width-18,white);
        }else{
        label(g,page==9?"Keep the server ticking. Scheduled scans use checkpoints.":page==8?(precise?"Purple regions contain proposed chunk locks. Gold marks existing chunk locks.":"Purple adds a full region lock. Polygon bounds may cover extra land."):page==2?health[14]:page==1?"Group/subgroup. Prefix ! to archive and lock. 16 characters.":"Blue Canvas   Orange Protected   Green Vanilla   Gray Edge",9,height-23,width-18,muted);
        label(g,confirmation!=null?"Confirm "+action+" for "+n+" region(s) "+pendingName:
            !note.isEmpty()?note:"Click to select   /   Shift: rectangle   /   Right click: toggle",9,height-11,width-18,white);
        }
        super.extractRenderState(g);
    }
    @Override public boolean mouseClicked(MouseButtonEvent event,boolean twice){
        int x=(int)event.x(),y=(int)event.y();
        if(data!=null && event.button()==2){pick(j->false);return true;}
        if(event.button()==0)for(var hit:hits)if(x>=hit.x && x<hit.x+hit.w && y>=hit.y && y<hit.y+17){
            hit.run.run();return true;
        }
        if(page==7)return super.mouseClicked(event,twice);
        if(data!=null && (event.button()==0||event.button()==1)){
            int target=at(x,y);
            if(target>=0){select(target,event.button()==1,event.hasShiftDown());return true;}
        }
        return super.mouseClicked(event,twice);
    }
}
