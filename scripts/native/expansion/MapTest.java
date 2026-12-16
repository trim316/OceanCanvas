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
                        }else{click(s,x,170);step++;}
                    }
                    case 6 -> {
                        check(msg.startsWith("oceancanvas/packages"),"package");
                        s.onFilesDrop(java.util.List.of(mc.gameDirectory.toPath().resolve(msg)));step++;
                    }
                    case 7 -> {check(msg.startsWith("Review merge"),"review");click(s,x,186);step++;}
                    case 8 -> {click(s,x,186);step++;}
                    case 9 -> {
                        if(reload){
                            check(v.frame().items().size()==2&&v.frame().items().getLast().parent()==1,"portable task");
                            check(v.sheet().paths().getFirst().name().equals("Tideway")&&v.sheet().images().getFirst().registrationPoints().size()==2,"portable sheet");
                            System.out.println("GROW PASS fresh transfer");mc.stop();return;
                        }
                        check(v.frame().items().size()==4 && v.frame().items().getLast().parent()==3,"merge");
                        growth.setValue("0 0 390 0");step=91;
                    }
                    case 91 -> {click(s,x,80);step=10;}
                    case 10 -> {
                        check(msg.startsWith("Preview")&&v.forecast().startsWith("320 192 256 1024 "),"preview");
                        if(++frames<10)return;
                        Screenshot.grab(mc,true);click(s,x+128,80);step++;
                    }
                    case 11 -> {click(s,x+128,80);step++;}
                    case 12 -> {check(msg.startsWith("Queued"),"queue");System.out.println("GROW PASS edit");mc.stop();}
                }
            }catch(Throwable t){t.printStackTrace();mc.stop();}
        });
    }
}
