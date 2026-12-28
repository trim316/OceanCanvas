package net.oceancanvas.v2;

import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import net.oceancanvas.v2.RegionJob.Region;

/** Server thread owns mutations. A stale map cannot overwrite a newer lock set. */
final class RegionProtection {
    private volatile Set<Region> locks;
    private final Path file, zonesFile, policiesFile;
    private volatile Map<String,String> policies;
    private volatile Map<Region,String> zones;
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
    private final Path preciseFile;
    private volatile ChunkLocks precise;
    ChunkLocks precise(){return precise;}
    boolean lockedChunk(int x,int z){
        return precise.has(x,z)||RegionJob.includes(locks,x*16,z*16);
    }
    void addChunks(BitSet proposed,UUID expected)throws IOException{
        if(!revision.equals(expected)||!intact())throw new IOException("Stale chunk protection");
        var mask=precise.copy();
        mask.or(proposed);
        var updated=new ChunkLocks(mask);
        updated.write(preciseFile);
        precise=updated;
        revision=UUID.randomUUID();
    }
    String managerGrid(CanvasGeometry area,Set<Region> vanilla){
        var grid=grid(area,vanilla);
        if(precise.empty())return grid;
        var cells=grid.toCharArray();
        int side=2*((area.radius()+511)/512);
        for(int i=0;i<cells.length;i++)
            if(cells[i]!='L'&&precise.intersects(new Region(i%side-side/2,i/side-side/2)))cells[i]='P';
        return new String(cells);
    }
    private UUID revision=UUID.randomUUID();

    RegionProtection(Path directory) throws IOException {
        preciseFile=directory.resolve(ChunkLocks.FILE);
        precise=ChunkLocks.read(preciseFile);
        policiesFile=directory.resolve("folder-policies");
        policies=readPolicies();
        file=directory.resolve(RegionJob.LOCKS);
        locks=RegionJob.read(file);
        zonesFile=directory.resolve("zones.regions");
        zones=readZones();
        for(var entry:zones.entrySet())if((archive(entry.getValue())||locked(entry.getValue(),policies))&&!locks.contains(entry.getKey()))
            throw new IOException("Missing archive lock on "+entry.getKey());
    }

    boolean intact() throws IOException {
        return precise.same(ChunkLocks.read(preciseFile)) && locks.equals(RegionJob.read(file)) && zones.equals(readZones())&&policies.equals(readPolicies());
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
        if(!intact())
            throw new IOException("Region files changed. Restart before editing.");
        var next=new HashSet<>(locks);
        var changed=new HashMap<>(zones);
        switch(action){
            case "protect" -> next.addAll(targets);
            case "unlock" -> {
                if(targets.stream().anyMatch(r->archive(zones.get(r))||locked(zones.get(r),policies)))throw new IOException("Remove archive or inherited protection before unlocking");
                next.removeAll(targets);
            }
            case "assign" -> {
                if(!validName(name))throw new IOException("Use letters, digits, - or _");
                // Write physical locks first. Clearing a folder never clears an existing lock.
                if(archive(name)||locked(name,policies))next.addAll(targets);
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

    private static final Set<String> RULES=Set.of("protect","quiet","both");
    private Map<String,String> readPolicies()throws IOException{
        if(Files.notExists(policiesFile))return Map.of();
        if(!Files.isRegularFile(policiesFile,LinkOption.NOFOLLOW_LINKS)||Files.size(policiesFile)>65536)
            throw new IOException("Invalid folder policies");
        var map=new TreeMap<String,String>();
        for(var row:Files.readAllLines(policiesFile)){
            if(row.isBlank())continue;
            var parts=row.split(" ");
            if(parts.length!=2||!validName(parts[0])||archive(parts[0])||!RULES.contains(parts[1])
                ||map.put(parts[0],parts[1])!=null)throw new IOException("Invalid policy");
        }
        return Map.copyOf(map);
    }
    private static String source(String name,Map<String,String> map,String property){
        if(name==null||map.isEmpty())return "";
        if(archive(name))name=name.substring(1);
        while(true){
            String rule=map.get(name);
            if(property.equals(rule)||"both".equals(rule))return name;
            int split=name.lastIndexOf('/');
            if(split<0)return "";
            name=name.substring(0,split);
        }
    }
    private static boolean locked(String name,Map<String,String> map){
        return !source(name,map,"protect").isEmpty();
    }
    boolean quiet(int chunkX,int chunkZ){
        var rules=policies;
        return !rules.isEmpty()&&!source(zones.get(new Region(chunkX>>5,chunkZ>>5)),rules,"quiet").isEmpty();
    }
    String explain(Region r){
        String zone=zones.getOrDefault(r,"");
        return "Region "+r+" zone="+zone+" locked="+locks.contains(r)+" protectedBy="+
            source(zone,policies,"protect")+" quietBy="+source(zone,policies,"quiet")+" archived="+archive(zone);
    }
    String policy(String[] args)throws IOException{
        if(args.length!=3&&args.length!=4)throw new IOException("policy FOLDER protect|quiet|both|clear [token]");
        String folder=args[1],rule=args[2];
        if(!validName(folder)||archive(folder)||!intact())throw new IOException("Invalid folder or changed region records");
        var map=new TreeMap<>(policies);
        if(rule.equals("clear"))map.remove(folder);
        else if(RULES.contains(rule))map.put(folder,rule);
        else throw new IOException("Expected protect, quiet, both or clear");
        if(map.size()>1600)throw new IOException("Folder limit");
        var next=new HashSet<>(locks);
        zones.forEach((r,z)->{if(locked(z,map))next.add(r);});
        String token=UUID.nameUUIDFromBytes((revision+" "+folder+" "+rule).getBytes(StandardCharsets.UTF_8)).toString();
        if(args.length==3)return "Policy "+folder+" "+rule+" adds "+(next.size()-locks.size())+" locks. Confirm "+token;
        if(!token.equals(args[3]))throw new IOException("Stale policy");
        Files.createDirectories(file.getParent());
        if(!next.equals(locks)){
            persist(file,next.stream().map(Region::toString).sorted().toList());
            locks=Set.copyOf(next);
            revision=UUID.randomUUID();
        }
        persist(policiesFile,map.entrySet().stream().map(e->e.getKey()+" "+e.getValue()).toList());
        policies=Map.copyOf(map);revision=UUID.randomUUID();
        return "Policy saved "+folder+" "+rule;
    }
    String regionCommand(CanvasGeometry area,String[] args)throws IOException{
        if(args[0].equals("policy"))return policy(args);
        if(args.length<3)throw new IOException("Expected region X Z");
        Region r=Region.parse(args[1]+" "+args[2]);
        if(!intersects(area,r))throw new IOException("Outside canvas");
        if(args[0].equals("explain"))return explain(r);
        if(args.length!=4&&args.length!=5)throw new IOException("zone RX RZ NAME|- [token]");
        String name=args[3];
        if(!name.equals("-")&&!validName(name))throw new IOException("Invalid folder");
        String token=UUID.nameUUIDFromBytes((revision+" "+r+" "+name).getBytes(StandardCharsets.UTF_8)).toString();
        if(args.length==4)return "Assign "+r+" to "+name+". Confirm "+token;
        if(!args[4].equals(token))throw new IOException("Stale region");
        Files.createDirectories(file.getParent());
        update(area,Set.of(r),revision,name.equals("-")?"clear":"assign",name);
        return explain(r);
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
