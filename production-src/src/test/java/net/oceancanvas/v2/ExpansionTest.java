package net.oceancanvas.v2;

import java.util.List;
import net.oceancanvas.v2.Projects.*;
import static net.oceancanvas.mod.project.OceanCanvasProjectData.RegionStage.*;
import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class ExpansionTest {
    final CanvasGeometry old=new CanvasGeometry(-250,-250,250,250);
    @Test void asymmetricAndLimits(){
        assertEquals(new CanvasGeometry(-512,-640,250,256),Expansion.grow(old,"262 390 0 6"));
        assertEquals(640,Expansion.grow(old,"390 0 0 0").radius());
        for(String bad:List.of("1 2 3 4","0 0 0 0","0 0 -1 0","10000 0 0 0"))
            assertThrows(IllegalArgumentException.class,()->Expansion.grow(old,bad));
    }
    @Test void signedCoordinates(){
        for(int x:new int[]{-625,-1,0,624})for(int z:new int[]{-625,-1,0,624}){
            var pos=Expansion.pos(Expansion.key(x,z));
            assertEquals(x,pos.x());assertEquals(z,pos.z());
        }
    }
    @Test void importKeepsLocalIds(){
        var a=new Item(1,Kind.PROJECT,"Bay","",0,64,0,0,0,RESERVED);
        var b=new Item(2,Kind.TASK,"Pier","",1,64,0,1,1,RESERVED);
        var book=new Book(1,2,3,List.of(new Frame("Start",0,List.of(a,b),1,"C","")));
        String body=Projects.JSON.toJson(new Projects.Package("OceanCanvas/1",List.of(a,b),1,null));
        var updated=Projects.change(book,new Request("import","2",body),"User","C","");
        var f=updated.history().getFirst();
        assertEquals(1,f.active());
        assertEquals(3,f.items().getLast().parent());
        assertEquals(3,f.items().getLast().needs());
        assertEquals(2,book.history().getFirst().items().size());
        assertThrows(IllegalArgumentException.class,()->Projects.unpack(body.replace("Canvas/1","Canvas/2")));
    }
}
