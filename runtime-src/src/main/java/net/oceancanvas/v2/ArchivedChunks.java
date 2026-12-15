package net.oceancanvas.v2;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.*;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.chunk.storage.SerializableChunkData;

/** Read-only Anvil reader for a trusted, stopped-world backup. Never opens live region files. */
final class ArchivedChunks implements AutoCloseable {
    private final ZipFile archive;
    private final ServerLevel world;
    private final Map<String, byte[]> regions = new HashMap<>();
    private final Map<ChunkPos, Snapshot> chunks = new HashMap<>();

    record Snapshot(CompoundTag structures, Map<Integer,LevelChunkSection> sections,
                    Map<BlockPos,CompoundTag> entities) {}

    ArchivedChunks(ServerLevel world, Path path, byte[] expected) throws IOException {
        this.world = world;
        if (!Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS))
            throw new IOException("Place a trusted backup named oceancanvas-repair.zip in the server folder.");
        archive = new ZipFile(path.toFile());
        try {
            for (String file : List.of("creation.intent", "creation.saved")) {
                if (!Arrays.equals(entry("oceancanvas-native/"+file,4096), expected))
                    throw new IOException("Backup belongs to another creation or is incomplete.");
            }
        } catch (IOException | RuntimeException e) {
            archive.close();
            throw e;
        }
    }

    private byte[] entry(String name, int limit) throws IOException {
        var e=archive.getEntry(name);
        if (e==null || e.getSize()<1 || e.getSize()>limit) throw new IOException("Missing or oversized "+name);
        try (var input=new CheckedInputStream(archive.getInputStream(e), new CRC32())) {
            byte[] bytes=input.readNBytes((int)e.getSize()+1);
            if (bytes.length!=e.getSize() || input.getChecksum().getValue()!=e.getCrc())
                throw new IOException("Invalid backup entry "+name);
            return bytes;
        }
    }

    Snapshot get(ChunkPos pos) throws IOException {
        if (chunks.containsKey(pos)) return chunks.get(pos);
        String file="dimensions/minecraft/overworld/region/r."+(pos.x()>>5)+"."+(pos.z()>>5)+".mca";
        if (!regions.containsKey(file)) {
            if (regions.size()>=4) throw new IOException("Structure exceeds region limit");
            regions.put(file,entry(file,32*1024*1024));
        }
        byte[] bytes=regions.get(file);
        var data=java.nio.ByteBuffer.wrap(bytes);
        if (bytes.length<8192) throw new IOException("Invalid region header");
        int header=data.getInt(4*((pos.x()&31)+32*(pos.z()&31)));
        long offset=(header>>>8)*4096L;
        if (offset<8192 || offset+5>bytes.length) throw new IOException("Missing backup chunk "+pos);
        int length=data.getInt((int)offset);
        if (length<2 || length+4L>(header&255)*4096L || offset+4+length>bytes.length
                || bytes[(int)offset+4]!=2) throw new IOException("Expected a complete zlib chunk "+pos);
        CompoundTag tag;
        try (var in=new DataInputStream(new InflaterInputStream(
                new ByteArrayInputStream(bytes,(int)offset+5,length-1)))) {
            tag=NbtIo.read(in,NbtAccounter.create(16L*1024*1024));
            if(in.read()!=-1) throw new IOException("Trailing chunk data");
        }
        if (tag.getIntOr("DataVersion",-1)!=net.minecraft.SharedConstants.getCurrentVersion().dataVersion().version())
            throw new IOException("Backup Minecraft version mismatch");
        var chunk=SerializableChunkData.parse(world,world.palettedContainerFactory(),tag);
        if (chunk==null || !chunk.chunkPos().equals(pos) || chunk.chunkStatus()!=ChunkStatus.FULL)
            throw new IOException("Invalid backup chunk "+pos);
        var sections=new HashMap<Integer,LevelChunkSection>();
        for (var section:chunk.sectionData()) if(section.chunkSection()!=null)
            sections.put(section.y(),section.chunkSection());
        var entities=new HashMap<BlockPos,CompoundTag>();
        for (var nbt:chunk.blockEntities()) {
            var position=net.minecraft.world.level.block.entity.BlockEntity.getPosFromTag(pos,nbt);
            if(entities.put(position,nbt)!=null) throw new IOException("Duplicate block entity");
        }
        var saved=new Snapshot(chunk.structureData(),sections,entities);
        chunks.put(pos,saved);
        return saved;
    }
    public void close() throws IOException { archive.close(); }
}
