package net.oceancanvas.v2;

import java.nio.file.*;
import java.util.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.oceancanvas.mod.project.OceanCanvasProjectData.RegionStage;
import static net.oceancanvas.v2.Projects.*;

/** Bookmark loaded or saved features, without generating new terrain. */
final class FeatureCatalog {
    static String run(MinecraftServer server,Path root,String[] a)throws Exception{
        return run(server,root,a,null);
    }
    static String run(MinecraftServer server,Path root,String[] a,StudioCanvas canvas)throws Exception{
        String scope=canvas==null?null:canvas.id;
        boolean atlas=a[0].equals("atlas");
        if(a.length>1 && a[1].equals("saved"))return SavedAtlas.command(server,root,a,canvas);
        if(a.length!=4&&a.length!=5)throw new IllegalArgumentException("catalog chunkX chunkZ radius [token]");
        int x=Integer.parseInt(a[1]),z=Integer.parseInt(a[2]),radius=Integer.parseInt(a[3]);
        if(x< -625||x>624||z< -625||z>624||radius<0||radius>32)throw new IllegalArgumentException("Range");
        var level=canvas==null?server.overworld():canvas.level(server);
        var session=NativeCanvas.session();
        var area=canvas==null?NativeCanvas.geometry():canvas.area;
        var grid=canvas==null?session.protection.grid(area,session.vanilla):canvas.protection.grid(area,Set.of());
        var zones=(canvas==null?session.protection:canvas.protection).zones(area);
        var path=root.getParent().resolve("projects-v1.json");
        var book=Files.exists(path)?Projects.load(path):new Book(1,0,1,List.of(new Frame("Start",0,List.of(),0,grid,zones,scope)));
        var history=new ArrayList<>(book.history());
        var head=history.getFirst();
        var items=new ArrayList<>(head.items());
        int next=book.next(),loaded=0;
        var known=new HashSet<String>();
        for(var item:items)if(Objects.equals(scope,item.dimension()))known.add(item.note());
        if(atlas){
            var plans=net.oceancanvas.mod.project.OceanCanvasPlanningData.get(level);
            for(var plan:plans.objects()){
                if(!plan.implemented()||plan.points().isEmpty())continue;
                var pt=plan.points().getFirst();
                if(Math.abs((pt.x()>>4)-x)>radius||Math.abs((pt.z()>>4)-z)>radius||!area.contains(pt.x(),pt.z()))continue;
                var c=level.getChunkSource().getChunkNow(pt.x()>>4,pt.z()>>4);
                String note="Implemented plan "+plan.id();
                if(c==null||!known.add(note))continue;
                int height=c.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE,pt.x()&15,pt.z()&15);
                items.add(new Item(next++,Kind.BOOKMARK,WorkspaceUpgrade.fit(plan.name(),48),note,
                    pt.x(),Math.clamp(height+1,-64,319),pt.z(),0,0,RegionStage.COMPLETE,List.of(),null,scope));
            }
        }
        var registry=level.registryAccess().lookupOrThrow(Registries.STRUCTURE);
        for(int j=z-radius;j<=z+radius;j++)for(int i=x-radius;i<=x+radius;i++){
            if(!area.contains(i*16+8,j*16+8))continue;
            var c=level.getChunkSource().getChunkNow(i,j);
            if(c==null)continue;
            loaded++;
            if(atlas){
                int min=320,max=-65,deep=0,peak=0;
                for(int k=0;k<256;k++){
                    int y=c.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR,k&15,k>>4);
                    if(y<min){min=y;deep=k;}
                    if(y>max){max=y;peak=k;}
                }
                for(int k:new int[]{136,deep,peak}){
                    int bx=i*16+(k&15),bz=j*16+(k>>4);
                    if(!area.contains(bx,bz))continue;
                    int y=c.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR,k&15,k>>4);
                    String biome=c.getBiome(bx,Math.clamp(y+1,-64,319),bz)
                        .unwrapKey().orElseThrow().identifier().toString();
                    String note="Biome "+biome;
                    if(known.add(note))items.add(new Item(next++,Kind.BOOKMARK,WorkspaceUpgrade.fit(biome,48),
                        note,bx,Math.clamp(y+1,-64,319),bz,0,0,RegionStage.COMPLETE,List.of(),null,scope));
                }
                String kind=min<62&&max>=62?"Shoreline":max-min>=20?"Steep relief":min<=20?"Deep basin":max>=100?"High ground":"";
                if(!kind.isEmpty()){
                    int key=kind.equals("Deep basin")?deep:peak;
                    int bx=i*16+(key&15),bz=j*16+(key>>4);
                    String note=kind+" sampled region "+(i>>5)+" "+(j>>5);
                    if(area.contains(bx,bz)&&known.add(note))items.add(new Item(next++,Kind.BOOKMARK,kind,note,bx,
                        Math.clamp((key==peak?max:min)+1,-64,319),bz,0,0,RegionStage.COMPLETE,List.of(),null,scope));
                }
            }
            for(var entry:c.getAllStarts().entrySet()){
                var start=entry.getValue();
                if(start.getPieces().isEmpty())continue;
                String key=registry.getKey(entry.getKey()).toString();
                String note="Natural "+key+" chunk "+i+" "+j;
                if(!known.add(note))continue;
                var p=start.getBoundingBox().getCenter();
                items.add(new Item(next++,Kind.BOOKMARK,WorkspaceUpgrade.fit(key,48),note,p.getX(),p.getY(),p.getZ(),0,0,RegionStage.COMPLETE,List.of(),null,scope));
            }
        }
        if(next==book.next())return (atlas?"No new Atlas entries in ":"No new starts in ")+loaded+" loaded chunks";
        Projects.validate(items);
        String token=UUID.nameUUIDFromBytes((book.sequence()+":"+PlanChannel.JSON.toJson(items)).getBytes(java.nio.charset.StandardCharsets.UTF_8)).toString();
        if(a.length==4)return "Catalog "+(next-book.next())+(atlas?" Atlas entries in ":" starts in ")+loaded+" loaded chunks. Confirm "+token;
        if(!a[4].equals(token))throw new IllegalArgumentException("Stale catalog");
        history.addFirst(new Frame("Natural features",System.currentTimeMillis(),items,head.active(),grid,zones,scope));
        if(history.size()>32)history.removeLast();
        Projects.store(path,new Book(1,book.sequence()+1,next,history));
        return "Catalog saved "+(next-book.next());
    }
}
