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
    private final Path file, zonesFile;
    private Map<Region,String> zones;
    private Map<Region,String> readZones() throws IOException {
        if(Files.notExists(zonesFile))return Map.of();
        if(!Files.isRegularFile(zonesFile,LinkOption.NOFOLLOW_LINKS)||Files.size(zonesFile)>65536)
            throw new IOException("Invalid zone file");
        var result=new HashMap<Region,String>();
        for(String line:Files.readAllLines(zonesFile)){
            if(line.isBlank())continue;
            String[] parts=line.split(" ",3);
            if(parts.length!=3 || !validName(parts[2]) ||
                result.put(Region.parse(parts[0]+" "+parts[1]),parts[2])!=null)
                throw new IOException("Invalid zone entry");
        }
        return Map.copyOf(result);
    }
    static boolean validName(String name){
        return name.length()<=16 && name.matches("!?[A-Za-z0-9_-]+(/[A-Za-z0-9_-]+)*");
    }
    static boolean archive(String zone){return zone!=null && zone.startsWith("!");}
    String zones(CanvasGeometry area){
        int n=(area.radius()+511)/512;
        var names=new StringJoiner(",");
        for(int z=-n;z<n;z++)for(int x=-n;x<n;x++)names.add(zones.getOrDefault(new Region(x,z),""));
        return names.toString();
    }
    private UUID revision=UUID.randomUUID();

    RegionProtection(Path directory) throws IOException {
        file=directory.resolve(RegionJob.LOCKS);
        locks=RegionJob.read(file);
        zonesFile=directory.resolve("zones.regions");
        zones=readZones();
        for(var entry:zones.entrySet())if(archive(entry.getValue())&&!locks.contains(entry.getKey()))
            throw new IOException("Missing archive lock on "+entry.getKey());
    }

    boolean intact() throws IOException {
        return locks.equals(RegionJob.read(file)) && zones.equals(readZones());
    }

    Set<Region> locks(){return locks;}
    UUID revision(){return revision;}

    static boolean intersects(CanvasGeometry area, Region r) {
        return r.x()*512<area.maxXExclusive() && r.z()*512<area.maxZExclusive()
            && (r.x()+1)*512>area.minX() && (r.z()+1)*512>area.minZ();
    }

    void update(CanvasGeometry area, Region r, UUID expected, boolean protect) throws IOException {
        update(area,Set.of(r),expected,protect?"protect":"unlock","");
    }

    void update(CanvasGeometry area,Set<Region> targets,UUID expected,String action,String name) throws IOException {
        if(!revision.equals(expected))throw new IOException("Stale selection. Refresh the map.");
        if(targets.isEmpty() || targets.stream().anyMatch(r->!intersects(area,r)))
            throw new IOException("Invalid selection");
        if(!locks.equals(RegionJob.read(file)) || !zones.equals(readZones()))
            throw new IOException("Region files changed. Restart before editing.");
        var next=new HashSet<>(locks);
        var changed=new HashMap<>(zones);
        switch(action){
            case "protect" -> next.addAll(targets);
            case "unlock" -> {
                if(targets.stream().anyMatch(r->archive(zones.get(r))))throw new IOException("Remove archive assignment before unlocking");
                next.removeAll(targets);
            }
            case "assign" -> {
                if(!validName(name))throw new IOException("Use letters, digits, - or _");
                // Write physical locks first. Clearing a folder never clears an existing lock.
                if(archive(name))next.addAll(targets);
                targets.forEach(r->changed.put(r,name));
            }
            case "clear" -> targets.forEach(changed::remove);
            default -> throw new IOException("Unknown rule");
        }
        if(!next.equals(locks)){
            persist(file,next.stream().map(Region::toString).sorted().toList());
            locks=Set.copyOf(next);
            revision=UUID.randomUUID();
        }
        if(!changed.equals(zones)){
            persist(zonesFile,changed.entrySet().stream().map(e->e.getKey()+" "+e.getValue()).sorted().toList());
            zones=Map.copyOf(changed);
        }else return;
        revision=UUID.randomUUID();
    }

    private static void persist(Path file,List<String> lines)throws IOException{
        Path tmp=Files.createTempFile(file.getParent(),"manager-", ".tmp");
        try {
            var bytes=StandardCharsets.UTF_8.encode(String.join("\n",lines)+"\n");
            try(var out=FileChannel.open(tmp,StandardOpenOption.WRITE,LinkOption.NOFOLLOW_LINKS)){
                while(bytes.hasRemaining())out.write(bytes);
                out.force(true);
            }
            Files.move(tmp,file,StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);

        } finally { Files.deleteIfExists(tmp); }
    }

    String grid(CanvasGeometry area,Set<Region> vanilla) {
        int n=(area.radius()+511)/512;
        StringBuilder grid=new StringBuilder(4*n*n);
        for(int z=-n;z<n;z++)for(int x=-n;x<n;x++){
            var r=new Region(x,z);
            grid.append(locks.contains(r)?'L':vanilla.contains(r)?'V':r.inside(area)?'C':'E');
        }
        return grid.toString();
    }
}
