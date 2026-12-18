package test;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
public class MapTest implements ClientModInitializer {
    int ticks;
    public void onInitializeClient(){
        ClientTickEvents.END_CLIENT_TICK.register(mc->{
            if(mc.player!=null && ++ticks>500)mc.stop();
            if(ticks>0&&mc.player==null)mc.stop();
        });
    }
}
