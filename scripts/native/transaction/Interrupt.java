import com.sun.jdi.*;
import com.sun.jdi.event.*;
import com.sun.jdi.request.*;
class Interrupt {
    public static void main(String[] args)throws Exception{
        var connector=Bootstrap.virtualMachineManager().attachingConnectors().stream()
            .filter(c->c.name().equals("com.sun.jdi.SocketAttach")).findFirst().orElseThrow();
        var config=connector.defaultArguments();
        config.get("hostname").setValue("127.0.0.1");
        config.get("port").setValue(args[0]);
        var vm=connector.attach(config);
        var type=vm.classesByName("net.oceancanvas.v2.RecoveryTransaction").getFirst();
        var request=vm.eventRequestManager().createBreakpointRequest(type.methodsByName("commit").getFirst().location());
        request.setSuspendPolicy(EventRequest.SUSPEND_ALL);
        request.enable();
        System.out.println("READY");
        while(true){
            var set=vm.eventQueue().remove(60000);
            if(set==null)throw new IllegalStateException();
            for(var event:set)if(event instanceof BreakpointEvent){
                System.out.println("INTERRUPTED before commit");
                vm.exit(87);return;
            }
            set.resume();
        }
    }
}
