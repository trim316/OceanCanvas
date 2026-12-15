package net.oceancanvas.v2;

import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import net.oceancanvas.v2.RegionJob.Region;

/** Server thread owns mutations. A stale map cannot overwrite a newer lock set. */
final class RegionProtection {
    private Set<Region> locks;
    private final Path file;
    private UUID revision=UUID.randomUUID();

    RegionProtection(Path directory) throws IOException {
        file=directory.resolve(RegionJob.LOCKS);
        locks=RegionJob.read(file);
    }

    Set<Region> locks(){return locks;}
    UUID revision(){return revision;}

    static boolean intersects(CanvasGeometry area, Region r) {
        return r.x()*512<area.maxXExclusive() && r.z()*512<area.maxZExclusive()
            && (r.x()+1)*512>area.minX() && (r.z()+1)*512>area.minZ();
    }

    void update(CanvasGeometry area, Region r, UUID expected, boolean protect) throws IOException {
        if(!revision.equals(expected)) throw new IOException("Stale selection. Refresh the map.");
        if(!intersects(area,r)) throw new IOException("Region outside this canvas.");
        if(!locks.equals(RegionJob.read(file))) throw new IOException("Protection file changed. Restart before editing.");
        var next=new HashSet<>(locks);
        if(protect ? !next.add(r) : !next.remove(r)) return;
        Path tmp=Files.createTempFile(file.getParent(),"protected-", ".tmp");
        try {
            var bytes=StandardCharsets.UTF_8.encode(String.join("\n",next.stream().map(Region::toString).sorted().toList())+"\n");
            try(var out=FileChannel.open(tmp,StandardOpenOption.WRITE,LinkOption.NOFOLLOW_LINKS)){
                while(bytes.hasRemaining())out.write(bytes);
                out.force(true);
            }
            Files.move(tmp,file,StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);
            locks=Set.copyOf(next);
            revision=UUID.randomUUID();
        } finally { Files.deleteIfExists(tmp); }
    }

    String grid(CanvasGeometry area,Set<Region> vanilla) {
        int n=(area.maxXExclusive()+511)/512;
        StringBuilder grid=new StringBuilder(4*n*n);
        for(int z=-n;z<n;z++)for(int x=-n;x<n;x++){
            var r=new Region(x,z);
            grid.append(locks.contains(r)?'L':vanilla.contains(r)?'V':r.inside(area)?'C':'E');
        }
        return grid.toString();
    }
}
