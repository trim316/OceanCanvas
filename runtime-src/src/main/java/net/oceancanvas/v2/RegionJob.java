package net.oceancanvas.v2;

import java.io.*;
import java.nio.file.*;
import java.security.*;
import java.util.*;
import java.util.zip.*;
import static java.nio.file.StandardOpenOption.*;

/** Offline, copy-only region regeneration. The source archive is never opened for writing. */
public final class RegionJob {
    static final String DIR="oceancanvas-native/";
    static final String LOCKS="protected.regions", VANILLA="vanilla.regions", JOB="regenerate.pending";
    public record Region(int x,int z) {
        public Region {
            if(x < -20 || x > 19 || z < -20 || z > 19) throw new IllegalArgumentException("Region outside canvas");
        }
        static Region parse(String line) {
            String[] pair=line.strip().split("\\s+");
            if(pair.length!=2) throw new IllegalArgumentException("Expected region X Z");
            return new Region(Integer.parseInt(pair[0]),Integer.parseInt(pair[1]));
        }
        public String toString() { return x+" "+z; }
        boolean inside(CanvasGeometry area) {
            return area.contains(x*512,z*512) && area.contains(x*512+511,z*512+511);
        }
    }
    static Set<Region> read(Path file) throws IOException {
        if(Files.notExists(file)) return Set.of();
        if(!Files.isRegularFile(file,LinkOption.NOFOLLOW_LINKS) || Files.size(file)>65536)
            throw new IOException("Invalid region metadata");
        Set<Region> result=new HashSet<>();
        for(String line:Files.readAllLines(file)) if(!line.isBlank()) result.add(Region.parse(line));
        return Set.copyOf(result);
    }
    static boolean includes(Set<Region> regions,int blockX,int blockZ) {
        return !regions.isEmpty() && (blockX>>9)>=-20 && (blockX>>9)<=19 && (blockZ>>9)>=-20 && (blockZ>>9)<=19 && regions.contains(new Region(blockX>>9,blockZ>>9));
    }
    static byte[] entry(ZipFile zip,String name) throws IOException {
        var e=zip.getEntry(DIR+name);
        if(e==null || e.getSize()<1 || e.getSize()>4096) throw new IOException("Invalid "+name);
        try(var in=zip.getInputStream(e)) {return in.readNBytes(4097);}
    }
    private static void check(ZipFile zip,Region r) throws IOException {
        for(int i=1;zip.getEntry(DIR+"expand-"+i+".txt")!=null;i++)
            if(zip.getEntry(DIR+"expansion-"+i+"/creation.saved")==null)
                throw new IOException("Complete expansion before region replacement");
        var intent=entry(zip,"creation.intent");
        if(!Arrays.equals(intent,entry(zip,"creation.saved")) || zip.getEntry(DIR+JOB)!=null)
            throw new IOException("Completed native world required");
        try(var in=new DataInputStream(new ByteArrayInputStream(intent))) {
            if(in.readInt()!=1) throw new IOException("Unknown schema");
            in.readLong(); in.readLong();
            if(!in.readUTF().equals("minecraft:overworld")) throw new IOException("Overworld only");
            in.readLong();
            if(!Set.of("26.2","26.4.1").contains(in.readUTF()) || !r.inside(new CanvasGeometry(in.readInt(),in.readInt(),in.readInt(),in.readInt())))
                throw new IOException("Select a full region inside a supported canvas");
        }
        if(ChunkLocks.read(zip).intersects(r))throw new IOException("Protected chunks in region");
        if(zip.getEntry(DIR+LOCKS)!=null) {
            try(var reader=new BufferedReader(new InputStreamReader(zip.getInputStream(zip.getEntry(DIR+LOCKS))))) {
                for(String line;(line=reader.readLine())!=null;)
                    if(!line.isBlank() && Region.parse(line).equals(r)) throw new IOException("Protected region");
            }
        }
    }
    static String hash(Path file) throws Exception {
        var digest=MessageDigest.getInstance("SHA-256");
        try(var stream=new DigestInputStream(Files.newInputStream(file),digest)) {
            stream.transferTo(OutputStream.nullOutputStream());
        }
        return HexFormat.of().formatHex(digest.digest());
    }
    public static void main(String[] args) throws Exception {
        if((args.length!=5 && args.length!=6) || !Set.of("vanilla","rewipe").contains(args[0]))
            throw new IllegalArgumentException("vanilla|rewipe trusted.zip NEW_WORLD regionX regionZ [confirmation]");
        var input=Path.of(args[1]).toRealPath();
        var dest=Path.of(args[2]).toAbsolutePath().normalize();
        var stage=dest.resolveSibling(dest.getFileName()+".partial");
        if(!Files.notExists(dest,LinkOption.NOFOLLOW_LINKS) || !Files.notExists(stage,LinkOption.NOFOLLOW_LINKS))
            throw new IOException("Destination must be unused");
        var r=new Region(Integer.parseInt(args[3]),Integer.parseInt(args[4]));
        String file="r."+r.x+"."+r.z+".mca";
        String base="dimensions/minecraft/overworld/";
        try(var zip=new ZipFile(input.toFile())) {
            check(zip,r);
            if(zip.getEntry(DIR+ChunkJob.MASK)!=null)throw new IOException("Use ChunkJob for worlds with chunk policies");
            if(zip.getEntry(base+"region/"+file)==null) throw new IOException("Missing terrain");
            if(zip.stream().anyMatch(e->e.getName().endsWith(".mcc"))) throw new IOException("External chunks unsupported");
        }
        String digest=hash(input);
        String token="REPLACE-"+args[0]+"-"+r.x+"-"+r.z+"-"+digest.substring(0,24);
        if(args.length==6 && !token.equals(args[5])) throw new IOException("Stale or incorrect confirmation");
        try(var zip=new ZipFile(input.toFile())) {
            var crossings=BoundaryReferences.scan(zip,r);
            if(!crossings.isEmpty()) {
                crossings.forEach(s->System.err.println("Crossing "+s));
                throw new IOException("Refusing to split "+crossings.size()+" referenced structures");
            }
        }
        System.out.printf("%s replaces player edits, containers, entities and POIs in 1024 chunks X %d..%d Z %d..%d in the copy. Borders can cut structures.%n",
                args[0],r.x*512,r.x*512+511,r.z*512,r.z*512+511);
        if(args.length==5) { System.out.println("Append "+token+" to confirm"); return; }
        WorldArchive.restore(input,stage);
        if(!hash(input).equals(digest)) throw new IOException("Archive changed");
        var metadata=stage.resolve(DIR);
        if(read(metadata.resolve(LOCKS)).contains(r)||ChunkLocks.read(metadata.resolve(ChunkLocks.FILE)).intersects(r)) throw new IOException("Protected region");
        var mask=new HashSet<>(read(metadata.resolve(VANILLA)));
        if(args[0].equals("vanilla")) mask.add(r); else mask.remove(r);
        Files.write(metadata.resolve(VANILLA),mask.stream().map(Region::toString).sorted().toList());
        Files.writeString(metadata.resolve(JOB),r.toString(),CREATE_NEW);
        // Only the isolated staging copy. Preserve all unselected region files.
        for(String kind:List.of("region","poi","entities"))
            Files.deleteIfExists(stage.resolve(base+kind).resolve(file));
        Files.move(stage,dest);
        System.out.println("Prepared copy. Start with the matching native settings and wait for OC finished.");
    }
}
