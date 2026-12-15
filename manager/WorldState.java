package net.oceancanvas.v2;

import java.io.*;
import java.nio.ByteBuffer;
import java.nio.channels.*;
import java.nio.file.*;
import java.util.*;
import net.oceancanvas.v2.RegionJob.Region;
import static java.nio.file.LinkOption.NOFOLLOW_LINKS;
import static java.nio.file.StandardOpenOption.*;

record WorldState(Path root, UUID identity, int width, long seed, boolean structures,
                  int rules, Set<Region> locks, Set<Region> vanilla) {
    interface Operation<T> { T run() throws IOException; }

    static <T> T stopped(Path root, Operation<T> action) throws IOException {
        if (!Files.isRegularFile(root.resolve("level.dat"), NOFOLLOW_LINKS) ||
            !Files.isDirectory(root.resolve(RegionJob.DIR), NOFOLLOW_LINKS))
            throw new IOException("Select a completed native OceanCanvas world.");
        try (var channel = FileChannel.open(root.resolve("session.lock"), WRITE, CREATE, NOFOLLOW_LINKS);
             var lock = channel.tryLock()) {
            if (lock == null) throw new IOException("Stop Minecraft and try again.");
            return action.run();
        } catch (OverlappingFileLockException ex) {
            throw new IOException("The world is in use.", ex);
        }
    }

    static WorldState open(Path path) throws IOException {
        Path root = path.toRealPath();
        if(root.getFileName()==null || root.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".partial"))
            throw new IOException("Select a completed world outside staging.");
        return stopped(root, () -> read(root));
    }

    private static byte[] receipt(Path p) throws IOException {
        if (!Files.isRegularFile(p, NOFOLLOW_LINKS) || Files.size(p)>4096)
            throw new IOException("Incomplete or invalid creation record.");
        return Files.readAllBytes(p);
    }

    private static WorldState read(Path root) throws IOException {
        Path dir = root.resolve(RegionJob.DIR);
        byte[] intent = receipt(dir.resolve("creation.intent"));
        if (!Arrays.equals(intent, receipt(dir.resolve("creation.saved"))) ||
            !Files.notExists(dir.resolve(RegionJob.JOB), NOFOLLOW_LINKS))
            throw new IOException("Finish the pending operation before managing this world.");
        try (var in = new DataInputStream(new ByteArrayInputStream(intent))) {
            if (in.readInt()!=1) throw new IOException("Unknown receipt schema.");
            UUID id = new UUID(in.readLong(),in.readLong());
            if (!in.readUTF().equals("minecraft:overworld")) throw new IOException("Expected Overworld.");
            long seed = in.readLong();
            if (!in.readUTF().equals("26.2")) throw new IOException("Expected Minecraft 26.2.");
            int minX=in.readInt(), minZ=in.readInt(), half=in.readInt(), endZ=in.readInt();
            if (half<16 || half>10000 || half!=endZ || minX!=-half || minZ!=-half ||
                in.readInt()!=-64 || in.readInt()!=320 || in.readInt()!=40 || in.readInt()!=62)
                throw new IOException("Unsupported canvas geometry.");
            int enabled=in.readUnsignedByte();
            int rules=in.available()==0 ? 0 : in.readUnsignedByte();
            if (enabled>1 || rules>7 || in.available()!=0) throw new IOException("Unknown generation settings.");
            var world = new WorldState(root,id,half*2,seed,enabled==1,rules,
                RegionJob.read(dir.resolve(RegionJob.LOCKS)),RegionJob.read(dir.resolve(RegionJob.VANILLA)));
            for (Region r : world.vanilla) if (!r.inside(world.area())) throw new IOException("Invalid restored region.");
            return world;
        }
    }

    CanvasGeometry area() { int h=width/2; return new CanvasGeometry(-h,-h,h,h); }
    boolean intersects(Region r) {
        int h=width/2;
        return r.x()*512<h && r.z()*512<h && (r.x()+1)*512>-h && (r.z()+1)*512>-h;
    }
    String flags() {
        return "-Doceancanvas.newSize="+width+" -Doceancanvas.vegetation="+((rules&1)!=0)
            +" -Doceancanvas.monuments="+((rules&2)==0)+" -Doceancanvas.shipwrecks="+((rules&4)==0);
    }

    WorldState change(Set<Region> selection, boolean protect) throws IOException {
        return stopped(root, () -> {
            if (!equals(read(root))) throw new IOException("World settings changed. Reopen the world.");
            var next = new HashSet<>(locks);
            for (Region r : selection) {
                if (!intersects(r)) throw new IOException("Outside canvas.");
                if (protect) next.add(r); else next.remove(r);
            }
            if (next.equals(locks)) return this;
            Path dir=root.resolve(RegionJob.DIR);
            Path tmp=Files.createTempFile(dir,"protected-", ".tmp");
            try {
                String lines=String.join("\n",next.stream().map(Region::toString).sorted().toList());
                try (var out=FileChannel.open(tmp,WRITE,NOFOLLOW_LINKS)) {
                    ByteBuffer bytes=java.nio.charset.StandardCharsets.UTF_8.encode(lines+"\n");
                    while(bytes.hasRemaining()) out.write(bytes);
                    out.force(true);
                }
                Files.move(tmp,dir.resolve(RegionJob.LOCKS),StandardCopyOption.ATOMIC_MOVE,
                           StandardCopyOption.REPLACE_EXISTING);
            } finally { Files.deleteIfExists(tmp); }
            return read(root);
        });
    }

    void backup(Path zip) throws IOException {
        if (!equals(open(root))) throw new IOException("Reopen the changed world.");
        WorldArchive.main(new String[]{"backup",root.toString(),zip.toString()});
    }

    record Preview(WorldState state,String mode,Region region,Path zip,Path copy,String token) {
        void confirm() throws Exception {
            if (!state.equals(open(state.root))) throw new IOException("World changed. Refresh before continuing.");
            RegionJob.main(new String[]{mode,zip.toString(),copy.toString(),""+region.x(),""+region.z(),token});
        }
    }

    Preview prepare(String mode, Region r, Path zip, Path copy) throws Exception {
        if (!Set.of("vanilla","rewipe").contains(mode)) throw new IOException("Unknown operation.");
        if (!r.inside(area()) || locks.contains(r)) throw new IOException("Pick an unlocked full region.");
        Path parent=copy.toAbsolutePath().getParent().toRealPath();
        if (parent.startsWith(root) || !Files.notExists(copy,NOFOLLOW_LINKS) ||
            copy.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".partial") ||
            !Files.notExists(copy.resolveSibling(copy.getFileName()+".partial"),NOFOLLOW_LINKS))
            throw new IOException("Use a new folder outside the world.");
        backup(zip);
        var digest=java.security.MessageDigest.getInstance("SHA-256");
        try(var stream=new java.security.DigestInputStream(Files.newInputStream(zip),digest)) {
            stream.transferTo(OutputStream.nullOutputStream());
        }
        // Pin the exact snapshot to the selection the operator confirmed.
        try(var archive=new java.util.zip.ZipFile(zip.toFile())) {
            for (String key : List.of("creation.intent","creation.saved",RegionJob.LOCKS,RegionJob.VANILLA)) {
                Path file=root.resolve(RegionJob.DIR).resolve(key);
                var entry=archive.getEntry(RegionJob.DIR+key);
                if (entry==null && Files.notExists(file,NOFOLLOW_LINKS)) continue;
                if (entry==null || entry.getSize()>65536 || !Files.isRegularFile(file,NOFOLLOW_LINKS))
                    throw new IOException("Snapshot metadata changed.");
                try(var stream=archive.getInputStream(entry)) {
                    if(!Arrays.equals(stream.readAllBytes(), Files.readAllBytes(file)))
                        throw new IOException("Snapshot metadata changed.");
                }
            }
        }
        if (!equals(open(root))) throw new IOException("World changed. Reopen it.");
        var args=new String[]{mode,zip.toString(),copy.toString(),""+r.x(),""+r.z()};
        RegionJob.main(args);
        String token="REPLACE-"+mode+"-"+r.x()+"-"+r.z()+"-"+HexFormat.of().formatHex(digest.digest(),0,12);
        return new Preview(this,mode,r,zip,copy,token);
    }
}
