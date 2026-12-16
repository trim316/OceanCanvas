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
import java.nio.file.*;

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
                if(step==50){
                    if(++frames<5)return;
                    mc.getConnection().sendCommand("oceancanvas manager");step++;return;
                }
                if(step==51&&screen instanceof NativeManagerScreen manager){click(manager,190,9);step++;return;}
                if(step>=20 && step<30 && screen instanceof NativeManagerScreen manager){
                    var health=(String[])get(manager,"health");
                    int a=manager.width-100;
                    check(health.length==16&&health[14].contains("MSPT"),"telemetry");
                    System.out.println("SCOPE "+step+" "+health[3]+" "+health[4]+" "+health[12]+" "+health[14]);
                    switch(step){
                        case 20 -> {click(manager,a,134);step++;}
                        case 21 -> {click(manager,a,9);step++;}
                        case 22 -> {click(manager,a,110);step++;}
                        case 23 -> {click(manager,a,130);step++;}
                        case 24 -> {if(health[3].equals("Scan complete")||health[3].equals("No coverage")){
                            check(health[12].equals("256 columns")||health[4].contains("1 skip"),"single chunk");
                            click(manager,a,110);step++;
                        }}
                        case 25 -> {click(manager,a,130);step++;}
                        case 26 -> {if(health[3].equals("Scan complete")&&!health[12].equals("256 columns")){
                            check(!health[12].equals("0 columns"),"selection coverage");
                            Screenshot.grab(mc,true);step++;
                        }}
                        case 27 -> {click(manager,120,9);step=30;}
                    }
                    return;
                }
                if(step>=30 && screen instanceof PlanningScreen plan){
                    if((boolean)get(plan,"waiting"))return;
                    if(step==30){click(plan,313,8);step++;return;}
                    int analysis=(int)get(plan,"analysis");
                    if(analysis==7||analysis==8)Screenshot.grab(mc,true);
                    if(analysis==9){System.out.println("GROW PASS scoped health and terrain");mc.stop();return;}
                    click(plan,plan.width-100,76);return;
                }
                if(!(screen instanceof ProjectScreen s)||(boolean)get(s,"waiting"))return;
                if((boolean)get(s,"busy"))return;
                View v=(View)get(s,"view");
                String msg=get(s,"message").toString();
                boolean edit=(boolean)get(s,"edit");
                var growth=(EditBox)get(s,"growth");
                int x=s.width/2+4;
                System.out.println("GROW step="+step+" op="+edit+" records="+v.frame().items().size()+" bounds="+v.bounds()+" forecast="+v.forecast()+" "+msg);
                switch(step){
                    case 2 -> {
                        if(v.bounds().equals("-250 -250 640 250")){
                            check(v.frame().items().size()==4 && v.frame().items().getLast().parent()==3,"retained import");
                            System.out.println("GROW PASS restart");mc.stop();return;
                        }
                        check(!edit,"viewer");
                        ClientPlayNetworking.send(new Request("expand",""+v.sequence(),"0 0 390 0"));step++;
                    }
                    case 3 -> {check(msg.startsWith("Operator"),"denied");click(s,201,10);step++;}
                    case 4 -> {
                        if(!edit){click(s,201,10);return;}
                        click(s,253,9);step++;
                    }
                    case 5 -> {
                        var transfer=mc.gameDirectory.toPath().resolve("transfer.oceanproject");
                        if(java.nio.file.Files.isRegularFile(transfer)){
                            check(v.frame().items().isEmpty()&&v.sheet().paths().isEmpty(),"empty destination");
                            s.onFilesDrop(java.util.List.of(transfer));step=7;reload=true;
                        }else{
                            var path=mc.gameDirectory.toPath().resolve("oceancanvas/imports/chart.png");
                            var asset=OceanCanvasReferenceAssetStore.importImage(path);
                            check(asset.assetId().equals(v.sheet().images().getFirst().assetId()),"reference");
                            var ties="0,0,0,0;32,0,32,0;32,32,32,32;0,32,-8,32";
                            var pts=OceanCanvasReferenceRegistration.parse(ties);
                            var tx=OceanCanvasReferenceRegistration.solve(pts);
                            check(OceanCanvasReferenceRegistration.bounds(pts,tx,32,32)[0]==-8,"warped bounds");
                            var result=OceanCanvasReferenceAssetStore.affineRegisteredAsset(asset.assetId(),ties);
                            check(result.width()>asset.width(),"warped tiles");
                            System.out.println("WARP PASS "+result.width()+"x"+result.height());
                            click(s,x+128,170);step++;
                        }
                    }
                    case 6 -> {
                        check(msg.startsWith("oceancanvas/packages"),"package");
                        check(Files.isRegularFile(mc.gameDirectory.toPath().resolve(msg)),"export");
                        click(s,16,8);step=49;
                    }
                    case 49 -> {click(s,x,238);step=50;}
                    case 52 -> {click(s,x+128,238);step++;}
                    case 53 -> {
                        check(msg.startsWith("Journal /"),"gallery");
                        click(s,85,8);step++;
                    }
                    case 54 -> {click(s,Math.min(s.width-158,s.height-52)+20,128);step++;}
                    case 55 -> {
                        check(msg.startsWith("Exported"),"atlas");
                        System.out.println("JOURNAL PASS capture, gallery and atlas");
                        s.onClose();step=20;
                    }
                    case 7 -> {check(msg.startsWith("Review merge"),"review");click(s,x,186);step++;}
                    case 8 -> {click(s,x,186);step++;}
                    case 9 -> {
                        check(reload&&v.frame().items().size()==2&&v.frame().items().getLast().parent()==1,"task");
                        check(v.sheet().paths().getFirst().name().equals("Tideway"),"path");
                        check(OceanCanvasReferenceAssetStore.exists(v.sheet().images().getFirst().assetId()),"image installed");
                        System.out.println("GROW PASS image transfer");mc.stop();
                    }
                }
            }catch(Throwable t){t.printStackTrace();mc.stop();}
        });
    }
}
