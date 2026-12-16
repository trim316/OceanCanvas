package net.oceancanvas.v2;

import java.util.List;
import net.oceancanvas.mod.project.OceanCanvasPlanningData;
import net.oceancanvas.mod.project.OceanCanvasPlanningData.*;
import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class PlanChannelTest {
    static final String ID="v_"+"1".repeat(32), CHILD="v_"+"2".repeat(32);
    private PlanningObject road(String id,String parent,boolean locked,int x){
        return new PlanningObject(id,"ROAD","Road",List.of(new Point(x,0)),true,locked,0,parent,"","SMOOTH",1,2,3,List.of(),"",false);
    }
    private void send(OceanCanvasPlanningData d,String op,PlanningObject v){
        PlanChannel.edit(d,new PlanChannel.Request(op,"",PlanChannel.JSON.toJson(v)));
    }
    @Test void noEditDuringUnlock(){
        var d=new OceanCanvasPlanningData();
        send(d,"path",road(ID,"",true,-10000));
        assertThrows(IllegalArgumentException.class,()->send(d,"path",road(ID,"",false,1)));
        assertThrows(IllegalArgumentException.class,()->send(d,"dropPath",road(ID,"",false,-10000)));
        send(d,"path",road(ID,"",false,-10000));
        assertFalse(d.object(ID).locked());
    }
    @Test void noCyclesOrOrphans(){
        var d=new OceanCanvasPlanningData();
        send(d,"path",road(ID,"",false,1));
        send(d,"path",road(CHILD,ID,false,2));
        assertThrows(IllegalArgumentException.class,()->send(d,"path",road(ID,CHILD,false,1)));
        assertThrows(RuntimeException.class,()->send(d,"dropPath",road(ID,"",false,1)));
        assertEquals(2,d.objects().size());
    }
    @Test void rejectInvalidCoordinatesAndLocalPaths(){
        assertThrows(IllegalArgumentException.class,()->PlanChannel.validate(road(ID,"",false,10001)));
        assertThrows(IllegalArgumentException.class,()->PlanChannel.validate(new ReferenceLayer(
            "r_"+"3".repeat(32),"demo","../foo",true,.5,false,0,0,90,90,0,0,List.of(),"")));
    }

    private PlanningObject endpoint(String id,int x,boolean lock){
        return new PlanningObject(id,"ROAD","Pier",List.of(new Point(x,0),new Point(50,0)),true,lock,0,"","","START=wharf",1,2,3,List.of(),"",false);
    }
    @Test void namedJointsMoveTogetherButNeverMoveALockedNeighbor(){
        var d=new OceanCanvasPlanningData();
        send(d,"path",endpoint(ID,2,false));
        send(d,"path",endpoint(CHILD,7,false));
        assertEquals(2,d.object(CHILD).points().getFirst().x());
        send(d,"path",endpoint(CHILD,9,false));
        assertEquals(9,d.object(ID).points().getFirst().x());
        send(d,"path",endpoint(ID,9,true));
        assertThrows(IllegalArgumentException.class,()->send(d,"path",endpoint(CHILD,3,false)));
        assertEquals(9,d.object(CHILD).points().getFirst().x());
    }
}
