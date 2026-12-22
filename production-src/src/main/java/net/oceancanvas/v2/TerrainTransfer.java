package net.oceancanvas.v2;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;
import java.security.*;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.*;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.chunk.storage.SerializableChunkData;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.world.phys.AABB;
import static java.nio.charset.StandardCharsets.UTF_8;

/** Transfer only full, unoccupied terrain from a trusted stopped sibling snapshot. */
final class TerrainTransfer {
    record Pair(LevelChunk chunk,LevelChunkSection[] prior,LevelChunkSection[] incoming,RecoveryData oldData,RecoveryData newData){}
    static byte[] read(ZipFile zip,String name,int max)throws IOException{
        var e=zip.getEntry(name);
        if(e==null||e.getSize()<0||e.getSize()>max)throw new IOException("Missing or oversized "+name);
        try(var in=zip.getInputStream(e)){
            byte[] bytes=in.readNBytes(max+1);
            if(bytes.length!=e.getSize())throw new IOException("Length mismatch");
            return bytes;
        }
    }
    static LevelChunkSection[] decode(ServerLevel level,byte[] bytes,int x,int z,boolean recover,List<RecoveryData> records,MessageDigest digest)throws IOException{
        var buffer=java.nio.ByteBuffer.wrap(bytes);
        int address=buffer.getInt(((z&31)*32+(x&31))*4);
        int offset=(address>>>8)*4096;
        if(offset<8192||offset>bytes.length-5||bytes[offset+4]!=2)throw new IOException("Missing or external chunk");
        int size=buffer.getInt(offset);
        if(size<2||size>bytes.length-offset-4||size>(address&255)*4096-4)throw new IOException("Invalid record");
        try(var in=new DataInputStream(new InflaterInputStream(new ByteArrayInputStream(bytes,offset+5,size-1)))){
            var tag=NbtIo.read(in,NbtAccounter.create(16*1024*1024));
            int version=tag.getIntOr("DataVersion",-1);
            int current=net.minecraft.SharedConstants.getCurrentVersion().dataVersion().version();
            if(version<0||version>current)throw new IOException("Unsupported donor version");
            if(version<current)tag=net.minecraft.util.datafix.DataFixTypes.CHUNK.updateToCurrentVersion(
                level.getServer().getFixerUpper(),tag,version);
            var structures=tag.getCompound("structures").orElseThrow();
            if(!recover)for(String key:List.of("starts","References"))
                if(!structures.getCompound(key).orElseThrow().isEmpty())throw new IOException("Donor structure");
            var data=SerializableChunkData.parse(level,level.palettedContainerFactory(),tag);
            if(data==null||data.chunkStatus()!=ChunkStatus.FULL||!data.lightCorrect()||(!recover&&!data.blockEntities().isEmpty())
                ||data.chunkPos().x()!=x||data.chunkPos().z()!=z)throw new IOException("Unsafe donor");
            var sections=new LevelChunkSection[24];
            for(var row:data.sectionData())if(row.y()>=-4&&row.y()<20)sections[row.y()+4]=row.chunkSection();
            for(var section:sections)if(section==null)throw new IOException("Incomplete donor column");
            if(recover)records.add(new RecoveryData(level,data,sections,digest));
            return sections;
        }
    }
    static void apply(ServerLevel level,Pair pair,boolean undo)throws IOException{
        var c=pair.chunk;
        var pos=c.getPos();
        var metadata=undo?pair.oldData:pair.newData;
        if(metadata!=null)for(var p:List.copyOf(c.getBlockEntitiesPos()))level.removeBlockEntity(p);
        var cursor=new BlockPos.MutableBlockPos();
        var source=undo?pair.prior:pair.incoming;
        for(int i=0;i<24;i++){
            var target=c.getSections()[i];
            var section=source[i];
            for(int y=0;y<16;y++)for(int x=0;x<16;x++)for(int z=0;z<16;z++){
                var state=section.getBlockState(x,y,z);
                if(target.getBlockState(x,y,z)==state)continue;
                cursor.set(pos.getMinBlockX()+x,i*16-64+y,pos.getMinBlockZ()+z);
                if(!level.setBlock(cursor,state,net.minecraft.world.level.block.Block.UPDATE_CLIENTS|net.minecraft.world.level.block.Block.UPDATE_SKIP_ALL_SIDEEFFECTS)&&level.getBlockState(cursor)!=state)
                    throw new IOException("Write failed "+cursor);
            }
            target.fillBiome(section::getBiome,0,0,0);
        }
        if(metadata!=null)metadata.install(level,c);
        c.markUnsaved();
        level.getChunkSource().chunkMap.resendBiomesForChunks(List.of(c));
    }
    static String run(CommandSourceStack src,Path root,String[] a)throws Exception{
        return run(src,root,a,null);
    }
    static String run(CommandSourceStack src,Path root,String[] a,StudioCanvas dimension)throws Exception{
        boolean studio=dimension!=null;
        if((a.length!=6&&a.length!=7)||!a[1].matches("[a-zA-Z0-9_-]{1,48}"))throw new IOException("transfer ARCHIVE minCX minCZ maxCX maxCZ [token]");
        int x=Integer.parseInt(a[2]),z=Integer.parseInt(a[3]),u=Integer.parseInt(a[4]),w=Integer.parseInt(a[5]);
        if(x< -625||z< -625||u>624||w>624||u<x||w<z)throw new IOException("Invalid canvas rectangle");
        var runtime=Runtime.getRuntime();
        long available=runtime.maxMemory()-runtime.totalMemory()+runtime.freeMemory();
        if((long)(u-x+1)*(w-z+1)*1048576L>available/2)throw new IOException("Insufficient heap for selection");
        var session=NativeCanvas.session();
        var server=src.getServer();
        var level=studio?dimension.level(server):server.overworld();
        if((!studio&&src.getLevel()!=level)||Maintenance.ownsScan())throw new IOException("Overworld must be idle");
        var dir=root.getParent();
        var archive=Path.of("oceancanvas-donors",a[1]+".zip");
        var digest=MessageDigest.getInstance("SHA-256");
        digest.update(session.completedIdentity());
        if(studio)digest.update(dimension.identity().getBytes(UTF_8));
        try(var pending=Files.newDirectoryStream(root,"transfer-*.pending")){
            if(pending.iterator().hasNext())throw new IOException("Interrupted transfer. Check backup and journal before continuing");
        }
        var batch=new ArrayList<Pair>();
        var plan=new StringBuilder();
        boolean recover=a[0].equals("recover");
        var oldRecords=new ArrayList<RecoveryData>();
        var newRecords=new ArrayList<RecoveryData>();
        if(recover&&level.players().stream().anyMatch(p->p.containerMenu!=p.inventoryMenu))throw new IOException("Close all menus first");
        digest.update(a[0].getBytes(UTF_8));
        int count=0;
        try(var zip=new ZipFile(archive.toFile())){
            String prefix=RegionJob.DIR;
            for(int depth=0;depth<=(studio?0:session.expansion.depth);depth++){
                String key=(depth==0?"":"expansion-"+depth+"/");
                byte[] saved=read(zip,prefix+key+"creation.saved",4096);
                if(!Arrays.equals(saved,Files.readAllBytes(dir.resolve(key+"creation.saved")))||
                   !Arrays.equals(saved,read(zip,prefix+key+"creation.intent",4096)))throw new IOException("Different world or expansion");
            }
            if(!studio&&(zip.getEntry(prefix+ChunkJob.PENDING)!=null||zip.getEntry(prefix+RegionJob.JOB)!=null||
                zip.getEntry(prefix+"expand-"+(session.expansion.depth+1)+".txt")!=null))throw new IOException("Pending or different expansion");
            var mask=new ChunkJob("");
            if(!studio&&zip.getEntry(prefix+ChunkJob.MASK)!=null){
                String text=new String(read(zip,prefix+ChunkJob.MASK,16000000),UTF_8);
                if(!ChunkJob.stamp(text.substring(37)).equals(text)||!text.substring(0,36).equals(new String(read(zip,prefix+ChunkJob.MASK+".id",64),UTF_8)))throw new IOException("Invalid donor mask");
                mask=new ChunkJob(text.substring(37));
            }
            Set<RegionJob.Region> natural=new HashSet<>();
            if(!studio&&zip.getEntry(prefix+RegionJob.VANILLA)!=null)
                new String(read(zip,prefix+RegionJob.VANILLA,65536),UTF_8).lines().filter(l->!l.isBlank()).map(RegionJob.Region::parse).forEach(natural::add);
            String priorFile="";byte[] bytes=null;
            for(int j=z;j<=w;j++)for(int i=x;i<=u;i++){
                var c=level.getChunkSource().getChunkNow(i,j);
                if(c==null||!c.isLightCorrect()||(studio?dimension.restricted(i,j):session.expansion.excluded(i,j)||RegionJob.includes(session.protection.locks(),i*16,j*16))
                    ||NativeCanvas.geometry(level).coverage(i,j)!=CanvasGeometry.Coverage.FULL||(!recover&&(!c.getBlockEntitiesPos().isEmpty()||
                    !c.getAllReferences().isEmpty()||!c.getAllStarts().isEmpty()))||
                    !level.getEntities((net.minecraft.world.entity.Entity)null,new AABB(i*16,-64,j*16,i*16+16,320,j*16+16)).isEmpty())
                    throw new IOException("Unloaded, protected, occupied or structure chunk "+i+","+j);
                String file=(studio?dimension.path:"dimensions/minecraft/overworld")+"/region/r."+(i>>5)+"."+(j>>5)+".mca";
                if(!priorFile.equals(file)){
                    bytes=read(zip,file,128*1024*1024);
                    digest.update(bytes);priorFile=file;
                }
                var incoming=decode(level,bytes,i,j,recover,newRecords,digest);
                var prior=Arrays.stream(c.getSections()).map(LevelChunkSection::copy).toArray(LevelChunkSection[]::new);
                if(recover)oldRecords.add(new RecoveryData(level,SerializableChunkData.copyOf(level,c),prior,digest));
                for(int k=0;k<24;k++){
                    for(int b=0;b<4096;b++){
                        var before=prior[k].getBlockState(b&15,b>>8,(b>>4)&15);
                        var after=incoming[k].getBlockState(b&15,b>>8,(b>>4)&15);
                        if((!recover&&(after.hasBlockEntity()||before.hasBlockEntity()))||before.is(net.minecraft.world.level.block.Blocks.MOVING_PISTON))throw new IOException("Block entity");
                        if(recover&&(before.hasBlockEntity()||after.hasBlockEntity())){
                            var location=new BlockPos(i*16+(b&15),k*16-64+(b>>8),j*16+((b>>4)&15));
                            RecoveryData.require(before.hasBlockEntity()==oldRecords.getLast().entities.containsKey(location)
                                &&after.hasBlockEntity()==newRecords.getLast().entities.containsKey(location),"Missing inventory or block entity data");
                        }
                        if(before!=after)count++;
                        int id=net.minecraft.world.level.block.Block.getId(before);
                        digest.update((byte)id);digest.update((byte)(id>>8));digest.update((byte)(id>>16));
                    }
                    for(int b=0;b<4096;b++)digest.update(prior[k].getBiome(b&15,b>>8,(b>>4)&15).toString().getBytes(UTF_8));
                }
                batch.add(new Pair(c,prior,incoming,recover?oldRecords.getLast():null,recover?newRecords.getLast():null));
                plan.append(mask.vanilla(i,j,natural)?"vanilla ":"rewipe ").append(i+" "+j+" "+i+" "+j+"\n");
            }
        }
        if(recover){RecoveryData.validate(oldRecords);RecoveryData.validate(newRecords);}
        String token=HexFormat.of().formatHex(digest.digest(plan.toString().getBytes(UTF_8))).substring(0,32);
        if(a.length==6)return (recover?"Overwrite containers, structures and ticks. ":"")+"Replace "+batch.size()+" full terrain chunks and biomes, "+count+" block edits. Confirm "+token;
        if(!token.equals(a[6]))throw new IOException("Stale transfer");
        var journal=root.resolve("transfer-"+UUID.randomUUID()+".preview");
        Expansion.publish(journal,(a[1]+" "+token+"\n"+plan).getBytes(UTF_8));
        var targets=RecoveryTransaction.regions(x,z,u,w,true,dimension);
        var transaction=RecoveryTransaction.begin(server,targets);
        int done=0;
        try{
            for(var pair:batch){done++;apply(level,pair,false);}
            if(!server.saveEverything(true,true,true))throw new IOException("Save refused");
            if(!studio)session.commitTransfer(plan.toString());
            transaction.commit();
        }catch(Exception failure){
            server.halt(false);
            throw failure;
        }
        return (studio?dimension.label+" ":"")+"Terrain transfer saved "+done;
    }
}
