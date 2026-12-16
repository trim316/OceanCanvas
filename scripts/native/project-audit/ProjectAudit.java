package test;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.oceancanvas.mod.project.OceanCanvasReleaseReadiness;

public class ProjectAudit implements ModInitializer {
    public void onInitialize(){
        ServerLifecycleEvents.SERVER_STARTED.register(server->{
            try {
                var report=OceanCanvasReleaseReadiness.audit(server.overworld());
                for(var gate:report.gates())
                    System.out.println("OC_PROJECT_GATE "+gate.id()+" "+gate.state()+" "+gate.name()+" "+gate.detail());
                System.out.println("OC_PROJECT_READY "+report.releaseReady());
            } finally {server.halt(false);}
        });
    }
}
