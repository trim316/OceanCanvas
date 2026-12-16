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
    @Test void maximumExpansionStrips()throws Exception{
        var all=new java.util.BitSet();
        all.set(0,1250*1250);
        for(int x=-16;x<16;x++)for(int z=-16;z<16;z++)all.clear(Expansion.key(x,z));
        var work=Expansion.ordered(all,Expansion.grow(old,"9750 9750 9750 9750"));
        assertEquals(1561476,work.length);
        for(int key:work){assertTrue(all.get(key));all.clear(key);}
        assertTrue(all.isEmpty());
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

    @Test void drainageConservesFlowAndRespectsMissingCells(){
        var flow=TerrainStudy.drainage(new int[]{5,5,5,2,-999,9,2,1},4);
        int total=0;
        for(int i=0;i<8;i++)if(flow.downstream()[i]==-1)total+=flow.accumulation()[i];
        assertEquals(7,total);
        assertEquals(7,flow.outlet()[0]);
        assertEquals(-1,flow.outlet()[4]);
        assertEquals(7,flow.accumulation()[7]);
    }
    @Test void sectionFollowsCorners(){
        var route=new TerrainStudy.Route(new int[][]{{0,0},{0,0},{3,0},{3,4}});
        assertEquals(7,route.length());
        assertEquals(3,route.coordinate(3.0/7,0));
        assertEquals(0,route.coordinate(3.0/7,1));
        assertEquals(2,route.coordinate(5.0/7,1));
    }
    @Test void segmentedRequestBindsToConnectionAndRevision(){
        var c=new Object();
        assertNull(Projects.append(c,new Request("begin","1","abc")));
        assertThrows(IllegalArgumentException.class,()->Projects.append(new Object(),new Request("finish","1","def")));
        assertEquals("abcdef",Projects.append(c,new Request("finish","1","def")));
        assertThrows(IllegalArgumentException.class,()->Projects.append(c,new Request("finish","1","def")));
        Projects.append(c,new Request("begin","2","abc"));
        assertThrows(IllegalArgumentException.class,()->Projects.append(c,new Request("finish","1","def")));
    }

    @Test void archiveLockPersistsUntilSeparatelyCleared(@org.junit.jupiter.api.io.TempDir java.nio.file.Path dir)throws Exception{
        var r=new RegionJob.Region(0,0);
        var targets=java.util.Set.of(r);
        var store=new RegionProtection(dir);
        store.update(old,targets,store.revision(),"assign","!Bay/Docks");
        var reload=new RegionProtection(dir);
        assertTrue(reload.locks().contains(r));
        assertThrows(java.io.IOException.class,()->reload.update(old,targets,reload.revision(),"unlock",""));
        reload.update(old,targets,reload.revision(),"clear","");
        assertTrue(new RegionProtection(dir).locks().contains(r));
        reload.update(old,targets,reload.revision(),"unlock","");
        assertFalse(new RegionProtection(dir).locks().contains(r));
        assertFalse(RegionProtection.validName("!Harbor//Pier"));
        assertFalse(RegionProtection.validName("!"));
    }
}
