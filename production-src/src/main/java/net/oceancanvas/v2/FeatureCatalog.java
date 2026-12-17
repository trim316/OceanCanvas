package net.oceancanvas.v2;

import java.nio.file.*;
import java.util.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.oceancanvas.mod.project.OceanCanvasProjectData.RegionStage;
import static net.oceancanvas.v2.Projects.*;

/** Bookmark features in already loaded chunks only, without generating new terrain. */
final class FeatureCatalog {
    static String run(MinecraftServer server,Path root,String[] a)throws Exception{
        if(a.length!=4&&a.length!=5)throw new IllegalArgumentException("catalog chunkX chunkZ radius [token]");
        int x=Integer.parseInt(a[1]),z=Integer.parseInt(a[2]),radius=Integer.parseInt(a[3]);
        if(x< -625||x>624||z< -625||z>624||radius<0||radius>32)throw new IllegalArgumentException("Range");
        var level=server.overworld();
        var session=NativeCanvas.session();
        var area=NativeCanvas.geometry();
        var grid=session.protection.grid(area,session.vanilla);
        var zones=session.protection.zones(area);
        var path=root.getParent().resolve("projects-v1.json");
        var book=Files.exists(path)?Projects.load(path):new Book(1,0,1,List.of(new Frame("Start",0,List.of(),0,grid,zones)));
        var history=new ArrayList<>(book.history());
        var head=history.getFirst();
        var items=new ArrayList<>(head.items());
        int next=book.next(),loaded=0;
        var registry=level.registryAccess().lookupOrThrow(Registries.STRUCTURE);
        for(int j=z-radius;j<=z+radius;j++)for(int i=x-radius;i<=x+radius;i++){
            if(!area.contains(i*16+8,j*16+8))continue;
            var c=level.getChunkSource().getChunkNow(i,j);
            if(c==null)continue;
            loaded++;
            for(var entry:c.getAllStarts().entrySet()){
                var start=entry.getValue();
                if(!start.isValid())continue;
                String key=registry.getKey(entry.getKey()).toString();
                String note="Natural "+key+" chunk "+i+" "+j;
                if(items.stream().anyMatch(t->t.note().equals(note)))continue;
                var p=start.getBoundingBox().getCenter();
                items.add(new Item(next++,Kind.BOOKMARK,key,note,p.getX(),p.getY(),p.getZ(),0,0,RegionStage.COMPLETE));
            }
        }
        if(next==book.next())return "No new starts in "+loaded+" loaded chunks";
        Projects.validate(items);
        String token=UUID.nameUUIDFromBytes((book.sequence()+":"+PlanChannel.JSON.toJson(items)).getBytes(java.nio.charset.StandardCharsets.UTF_8)).toString();
        if(a.length==4)return "Catalog "+(next-book.next())+" starts in "+loaded+" loaded chunks. Confirm "+token;
        if(!a[4].equals(token))throw new IllegalArgumentException("Stale catalog");
        history.addFirst(new Frame("Natural features",System.currentTimeMillis(),items,head.active(),grid,zones));
        if(history.size()>32)history.removeLast();
        Projects.store(path,new Book(1,book.sequence()+1,next,history));
        return "Catalog saved "+(next-book.next());
    }
}
