package net.oceancanvas.v2;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;
import static net.oceancanvas.v2.RegionJob.*;

/** Durable copy-only workflow. Rectangle coordinates are inclusive chunks. */
public final class ChunkJob {
    static final String MASK="chunk-policy", PENDING="chunks.pending";
    final BitSet selected=new BitSet(), natural=new BitSet();
    static int key(int x,int z){return (z+625)*1250+x+625;}
    static boolean has(BitSet bits,int x,int z){
        return x>=-625&&x<625&&z>=-625&&z<625&&bits.get(key(x,z));
    }
    boolean vanilla(int x,int z,Set<Region> regions){
        return has(selected,x,z)?has(natural,x,z):includes(regions,x*16,z*16);
    }
    ChunkJob(String plan){
        for(String line:plan.lines().toList()){
            if(line.isBlank()||line.startsWith("#"))continue;
            String[] a=line.trim().split("\\s+");
            if(a.length!=5||!Set.of("vanilla","rewipe").contains(a[0]))throw new IllegalArgumentException(line);
            int x=Integer.parseInt(a[1]),z=Integer.parseInt(a[2]),u=Integer.parseInt(a[3]),w=Integer.parseInt(a[4]);
            if(x>u||z>w||x< -625||z< -625||u>=625||w>=625)throw new IllegalArgumentException(line);
            for(int j=z;j<=w;j++){
                selected.set(key(x,j),key(u,j)+1);
                natural.set(key(x,j),key(u,j)+1,a[0].equals("vanilla"));
            }
        }
    }
    static ChunkJob load(Path path)throws IOException{
        if(Files.notExists(path)){
            if(path.endsWith(MASK)&&Files.exists(path.resolveSibling(MASK+".id")))throw new IOException("Missing chunk policy");
            return new ChunkJob("");
        }
        String content=Files.readString(path);
        if(content.length()<37||!stamp(content.substring(37)).equals(content))throw new IOException("Invalid workflow checksum");
        if(path.endsWith(MASK)&&!Files.readString(path.resolveSibling(MASK+".id")).equals(content.substring(0,36)))
            throw new IOException("Chunk policy changed");
        return new ChunkJob(content.substring(37));
    }
    static String stamp(String text){return UUID.nameUUIDFromBytes(text.getBytes(java.nio.charset.StandardCharsets.UTF_8))+"\n"+text;}
    static CanvasGeometry bounds(ZipFile zip,String prefix)throws IOException{
        byte[] intent=entry(zip,prefix+"creation.intent");
        if(!Arrays.equals(intent,entry(zip,prefix+"creation.saved")))throw new IOException("Incomplete job");
        try(var in=new DataInputStream(new ByteArrayInputStream(intent))){
            if(in.readInt()!=1)throw new IOException("Schema");
            in.readLong();in.readLong();
            if(!in.readUTF().equals("minecraft:overworld"))throw new IOException("Dimension");
            in.readLong();
            if(!java.util.Set.of("26.2","26.4.1").contains(in.readUTF()))throw new IOException("Version");
            return new CanvasGeometry(in.readInt(),in.readInt(),in.readInt(),in.readInt());
        }
    }
    static void clear(Path root,Region r,BitSet slots)throws IOException{
        for(String kind:List.of("region","entities","poi")){
            Path file=root.resolve("dimensions/minecraft/overworld/"+kind+"/r."+r.x()+"."+r.z()+".mca");
            if((Files.notExists(file)||Files.size(file)==0)&&!kind.equals("region"))continue;
            if(Files.size(file)<8192)throw new IOException("Invalid header");
            try(var out=new RandomAccessFile(file.toFile(),"rw")){
                for(int i=slots.nextSetBit(0);i>=0;i=slots.nextSetBit(i+1)){
                    out.seek(i*4);out.writeInt(0);
                    out.seek(4096+i*4);out.writeInt(0);
                }
                out.getFD().sync();
            }
        }
    }
    public static void main(String[] args)throws Exception{
        if(args.length<3||args.length>4)throw new IllegalArgumentException("trusted.zip NEW_WORLD plan.txt [confirmation]");
        Path input=Path.of(args[0]).toRealPath(),dest=Path.of(args[1]).toAbsolutePath().normalize();
        Path stage=dest.resolveSibling(dest.getFileName()+".partial");
        if(!Files.notExists(dest,LinkOption.NOFOLLOW_LINKS)||!Files.notExists(stage,LinkOption.NOFOLLOW_LINKS))throw new IOException("Destination occupied");
        String plan=Files.readString(Path.of(args[2]))+"\n";
        var job=new ChunkJob(plan);
        if(job.selected.isEmpty())throw new IOException("Empty plan");
        var grouped=new HashMap<Region,BitSet>();
        String digest=hash(input);
        String token="REPLACE-"+HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(
            (digest+"\n"+dest+"\n"+plan).getBytes(java.nio.charset.StandardCharsets.UTF_8))).substring(0,32);
        if(args.length==4&&!token.equals(args[3]))throw new IOException("Stale confirmation");
        try(var zip=new ZipFile(input.toFile())){
            if(zip.getEntry(DIR+JOB)!=null||zip.getEntry(DIR+PENDING)!=null||zip.stream().anyMatch(e->e.getName().endsWith(".mcc")))
                throw new IOException("Pending job or external chunk");
            var area=bounds(zip,"");
            var eligible=new BitSet();
            for(int k:job.selected.stream().toArray())if(area.coverage(k%1250-625,k/1250-625)==CanvasGeometry.Coverage.FULL)eligible.set(k);
            for(int i=1;zip.getEntry(DIR+"expand-"+i+".txt")!=null;i++){
                String prefix="expansion-"+i+"/";
                area=bounds(zip,prefix);
                try(var in=zip.getInputStream(zip.getEntry(DIR+prefix+"targets.bin"))){
                    byte[] bytes=in.readNBytes(195314);
                    if(bytes.length>195313||!UUID.nameUUIDFromBytes(bytes).toString().equals(new String(entry(zip,prefix+"targets.id"),java.nio.charset.StandardCharsets.UTF_8)))throw new IOException("Bad expansion");
                    eligible.or(BitSet.valueOf(bytes));
                }
            }
            var precise=ChunkLocks.read(zip);
            var locks=new HashSet<Region>();
            if(zip.getEntry(DIR+LOCKS)!=null)try(var reader=new BufferedReader(new InputStreamReader(zip.getInputStream(zip.getEntry(DIR+LOCKS))))){
                reader.lines().filter(s->!s.isBlank()).map(Region::parse).forEach(locks::add);
            }
            for(int k:job.selected.stream().toArray()){
                int x=k%1250-625,z=k/1250-625;
                Region r=new Region(x>>5,z>>5);
                if(!eligible.get(k)||precise.has(x,z)||locks.contains(r)||area.coverage(x,z)!=CanvasGeometry.Coverage.FULL)throw new IOException("Protected or outside "+x+","+z);
                grouped.computeIfAbsent(r,t->new BitSet()).set((z&31)*32+(x&31));
            }
            for(BitSet group:List.of(job.natural,(BitSet)job.selected.clone())){
                if(group!=job.natural)group.andNot(job.natural);
                if(!BoundaryReferences.scan(zip,group).isEmpty())throw new IOException("Would split structure");
            }
        }
        System.out.println("Copy loses edits, loot, POIs and entities in "+job.selected.cardinality()+" chunks, vanilla="+job.natural.cardinality());
        if(args.length==3){System.out.println("Append "+token+" to confirm");return;}
        WorldArchive.restore(input,stage);
        if(!hash(input).equals(digest))throw new IOException("Archive changed");
        Path dir=stage.resolve(DIR),mask=dir.resolve(MASK);
        load(mask);
        Files.writeString(mask,stamp((Files.exists(mask)?Files.readString(mask).substring(37):"")+plan));
        Files.writeString(dir.resolve(MASK+".id"),Files.readString(mask).substring(0,36));
        Files.writeString(dir.resolve(PENDING),stamp(plan),StandardOpenOption.CREATE_NEW);
        for(var e:grouped.entrySet())clear(stage,e.getKey(),e.getValue());
        Files.move(stage,dest);
    }
}
