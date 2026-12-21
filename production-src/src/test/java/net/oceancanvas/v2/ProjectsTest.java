package net.oceancanvas.v2;

import java.util.List;
import net.oceancanvas.v2.Projects.*;
import static net.oceancanvas.mod.project.OceanCanvasProjectData.RegionStage.*;
import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class ProjectsTest {
    @Test void bundleScopeMustBeUniqueAndVersioned(){
        var a=new PlanChannel.Sheet(List.of(),List.of(),"oceancanvas:canvas_ruby");
        var b=new PlanChannel.Sheet(List.of(),List.of(),"oceancanvas:canvas_cove");
        var tasks=List.of(item(1,0,0,false));
        var all=new Projects.Package("OceanCanvas/2",tasks,0,null,List.of(a,b));
        assertEquals(all,Projects.unpack(Projects.JSON.toJson(all)));
        for(var broken:List.of(new Projects.Package("OceanCanvas/2",tasks,0,null,List.of(a,a)),
                               new Projects.Package("OceanCanvas/1",tasks,0,null,List.of(a)),
                               new Projects.Package("OceanCanvas/2",tasks,0,a,List.of(b)))){
            assertThrows(IllegalArgumentException.class,()->Projects.unpack(Projects.JSON.toJson(broken)));
        }
    }

    @Test void legacyAndNamedMapsRoundTrip(){
        var old=new Frame("Start",0,List.of(item(1,0,0,false)),0,"C","");
        var original=Projects.JSON.fromJson(Projects.JSON.toJson(old),Frame.class);
        assertEquals("minecraft:overworld",original.worldKey());
        assertEquals("minecraft:overworld",original.items().getFirst().worldKey());
        var marker=new Item(2,Kind.BOOKMARK,"Port","",0,65,0,0,0,COMPLETE,List.of(),null,"oceancanvas:canvas_ruby");
        var book=Projects.change(new Book(1,0,2,List.of(old)),new Request("save","0",Projects.JSON.toJson(marker)),
            "Tester","L","Bay",marker.dimension());
        assertEquals(marker.dimension(),book.history().getFirst().worldKey());
        var pack=new Projects.Package("OceanCanvas/1",List.of(marker),0,null);
        var imported=Projects.change(book,new Request("import","1",Projects.JSON.toJson(pack)),"Tester","C","");
        assertEquals(marker.dimension(),imported.history().getFirst().items().getLast().dimension());
        assertEquals(old,imported.history().getLast());
    }
    @Test void unsupportedScopeRejected(){
        for(String invalid:List.of("minecraft:the_end","oceancanvas:canvas_../other","oceancanvas:canvas_")){
            var marker=new Item(1,Kind.BOOKMARK,"Port","",0,65,0,0,0,COMPLETE,List.of(),null,invalid);
            assertThrows(IllegalArgumentException.class,()->Projects.validate(List.of(marker)));
        }
    }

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
