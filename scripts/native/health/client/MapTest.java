package test;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.input.*;
import net.oceancanvas.mod.gui.NativeManagerScreen;
import net.oceancanvas.v2.ManagerNetwork;

public class MapTest implements ClientModInitializer {
    int phase,tick;
    void click(NativeManagerScreen s,int y){
        s.mouseClicked(new MouseButtonEvent(s.width-80,y,new MouseButtonInfo(0,0)),false);
    }
    public void onInitializeClient(){
        ClientTickEvents.END_CLIENT_TICK.register(mc->{
            if(++tick%20!=0)return;
            if(tick>1800){mc.stop();return;}
            if(mc.player==null || mc.getConnection()==null)return;
            if(phase==0){mc.getConnection().sendCommand("oceancanvas manager");phase++;return;}
            if(!(mc.gui.screen() instanceof NativeManagerScreen s))return;
            try{
                var field=s.getClass().getDeclaredField("data");field.setAccessible(true);
                var d=(ManagerNetwork)field.get(s);
                if(d==null)return;
                String[] h=d.health().split("[|]",-1);
                System.out.println("HEALTH step="+phase+" op="+d.operator()+" "+d.health().replace(h[11].isEmpty()?"NONE":h[11],"TOKEN")+" "+d.message());
                switch(phase){
                    case 1 -> {click(s,8);phase++;}
                    case 2 -> {if(!d.operator()){click(s,130);phase++;}}
                    case 3 -> {if(d.operator() && Math.abs(mc.player.getBlockX())<5){click(s,130);phase++;}}
                    case 4 -> {if(h[3].equals("Scan complete")){
                        if(!h[0].contains("R")||!h[7].equals("Missing seals 1"))throw new AssertionError("undetected damage");
                        net.minecraft.client.Screenshot.grab(mc,true);
                        click(s,150);phase++;
                    }}
                    case 5 -> {click(s,171);phase++;}
                    case 6 -> {click(s,114);phase++;}
                    case 7 -> {if(h[10].equals("Seals 1")){click(s,152);phase++;}}
                    case 8 -> {if(h[9].equals("Seals fixed 1")){
                        var f=s.getClass().getDeclaredField("anchorBox");f.setAccessible(true);
                        ((net.minecraft.client.gui.components.EditBox)f.get(s)).setValue("-299 49 -302");
                        click(s,94);phase++;
                    }}
                    case 9 -> {if(h[10].startsWith("Fill ")){
                        net.minecraft.client.Screenshot.grab(mc,true);
                        click(s,152);phase++;
                    }}
                    case 10 -> {if(h[9].startsWith("Blocks fixed")){click(s,192);phase++;}}
                    case 11 -> phase++;
                    case 12 -> {click(s,130);phase++;}
                    case 13 -> {if(h[3].equals("Scan complete") && h[8].contains(",") && h[7].equals("Missing seals 0")){
                        if(!h[5].equals("0 flagged")||!h[0].contains("G"))throw new AssertionError("unclean rescan");
                        net.minecraft.client.Screenshot.grab(mc,true);phase++;
                    }}
                    case 14 -> {if(!d.operator() && h[1].equals("READ ONLY")){System.out.println("HEALTH client PASS");mc.stop();}}
                }
            }catch(Exception e){throw new RuntimeException(e);}
        });
    }
}