package net.oceancanvas.v2;

import java.util.List;
import net.oceancanvas.v2.Projects.*;
import static net.oceancanvas.mod.project.OceanCanvasProjectData.RegionStage.*;
import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class ProjectsTest {
    Item item(int id,int parent,int needs,boolean complete){
        return new Item(id,Kind.PROJECT,"Site","",0,64,0,parent,needs,complete?COMPLETE:RESERVED);
    }
    @Test void mixedCyclesAndMissingLinks(){
        assertThrows(IllegalArgumentException.class,()->Projects.validate(List.of(item(1,2,0,false),item(2,0,1,false))));
        assertThrows(IllegalArgumentException.class,()->Projects.validate(List.of(item(1,0,2,false))));
    }
    @Test void blockedCompletion(){
        assertThrows(IllegalArgumentException.class,()->Projects.validate(List.of(item(1,0,0,false),item(2,0,1,true))));
        assertThrows(IllegalArgumentException.class,()->Projects.validate(List.of(item(1,0,0,true),item(2,1,0,false))));
        Projects.validate(List.of(item(1,0,0,true),item(2,0,1,true)));
    }
    @Test void boundedHistoryPreservesCurrentMap(){
        Book b=new Book(1,0,2,List.of(new Frame("Start",0,List.of(item(1,0,0,false)),1,"C","")));
        for(int i=0;i<40;i++)b=Projects.change(b,new Request("snapshot","","Point"),"User","C","");
        assertEquals(32,b.history().size());
        var restored=Projects.change(b,new Request("restore","","3"),"User","L","Bay");
        assertEquals("L",restored.history().getFirst().grid());
        assertEquals("Bay",restored.history().getFirst().zones());
        assertEquals(41,restored.sequence());
    }
}
