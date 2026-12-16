package net.oceancanvas.v2;

import java.util.*;
import java.nio.file.*;
import java.io.*;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.placement.*;

final class StructurePolicy {
    record Zone(int x,int z,int u,int w,int percent){}
    record Rule(String kind,RandomSpreadStructurePlacement grid,int salt,List<Zone> zones){
        int chance(int x,int z){
            for(var r:zones.reversed())if(x>=r.x&&x<=r.u&&z>=r.z&&z<=r.w)return r.percent;
            return 0;
        }
        boolean matches(long seed,ChunkPos p){
            return grid.getPotentialStructureChunk(seed,p.x(),p.z()).equals(p)
                && new SplittableRandom(seed^p.pack()^salt).nextInt(100)<chance(p.x(),p.z());
        }
    }
    static List<Rule> open(Path dir)throws IOException{
        Path file=dir.resolve("structures.rules");
        String input=System.getProperty("oceancanvas.structureRules");
        String saved=Files.exists(file)?Files.readString(file):"";
        Path id=dir.resolve("structures.id");
        if(Files.exists(id)||!saved.isEmpty()){
            if(!UUID.nameUUIDFromBytes(saved.getBytes(java.nio.charset.StandardCharsets.UTF_8)).toString().equals(Files.readString(id)))
                throw new IOException("Structure policy changed");
        }
        String text=input==null?saved:Files.readString(Path.of(input));
        boolean fresh=Files.notExists(dir.resolve("creation.intent"));
        if(!fresh&&!saved.equals(text))throw new IOException("Structure rules are creation-only");
        if(text.isEmpty())return List.of();
        var rules=new LinkedHashMap<String,Rule>();
        for(String line:text.lines().toList()){
            if(line.isBlank()||line.startsWith("#"))continue;
            var a=line.trim().split("\\s+");
            if(a.length!=9||!Set.of("monument","ship","cold","warm","portal").contains(a[0]))throw new IOException(line);
            int[] n=Arrays.stream(a,1,9).mapToInt(Integer::parseInt).toArray();
            if(n[0]<8||n[0]>1024||n[1]<5||n[1]>=n[0]||n[2]<0||n[3]<0||n[3]>100||n[4]>n[6]||n[5]>n[7])throw new IOException(line);
            var r=rules.computeIfAbsent(a[0],k->new Rule(k,new RandomSpreadStructurePlacement(n[0],n[1],RandomSpreadType.LINEAR,n[2]),n[2],new ArrayList<>()));
            if(r.grid.spacing()!=n[0]||r.grid.separation()!=n[1]||r.salt!=n[2])throw new IOException("Conflicting grid");
            r.zones.add(new Zone(n[4],n[5],n[6],n[7],n[3]));
        }
        if(rules.isEmpty())throw new IOException("Empty rules");
        if(fresh&&Files.notExists(file)){
            Files.createDirectories(dir);
            Files.writeString(file,text,StandardOpenOption.CREATE_NEW);
            Files.writeString(id,UUID.nameUUIDFromBytes(text.getBytes(java.nio.charset.StandardCharsets.UTF_8)).toString(),StandardOpenOption.CREATE_NEW);
        }
        return List.copyOf(rules.values());
    }
}
