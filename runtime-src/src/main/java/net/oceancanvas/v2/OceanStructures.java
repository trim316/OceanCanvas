package net.oceancanvas.v2;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.*;
import net.minecraft.world.level.biome.*;
import net.minecraft.world.level.chunk.*;
import net.minecraft.world.level.chunk.status.WorldGenContext;
import net.minecraft.world.level.levelgen.structure.*;
import net.minecraft.world.level.levelgen.structure.placement.*;

/** Seeded vanilla placement grids. Only install pieces fully inside the direct terrain zone. */
public final class OceanStructures {
    private static final RandomSpreadStructurePlacement SHIPS =
        new RandomSpreadStructurePlacement(24,4,RandomSpreadType.LINEAR,165745295);
    private static final RandomSpreadStructurePlacement MONUMENTS =
        new RandomSpreadStructurePlacement(32,5,RandomSpreadType.TRIANGULAR,10387313);
    private OceanStructures() {}

    public static boolean interior(ServerLevel level, ChunkPos pos) {
        if (!NativeCanvas.inCanvas(level,pos)) return false;
        var area=NativeCanvas.geometry();
        return area.contains(pos.getMinBlockX()-128,pos.getMinBlockZ()-128)
            && area.contains(pos.getMinBlockX()+143,pos.getMinBlockZ()+143);
    }

    public static void starts(WorldGenContext context, ChunkAccess chunk) {
        var level=context.level();
        if (!level.getServer().getWorldGenSettings().options().generateStructures()) return;
        var pos=chunk.getPos();
        long seed=level.getSeed();
        int rules=NativeCanvas.session().rules;
        if ((rules&2)==0 && candidate(MONUMENTS,seed,pos)) {
            make(context,chunk,BuiltinStructures.OCEAN_MONUMENT);
        } else if ((rules&4)==0 && candidate(SHIPS,seed,pos)) {
            for(int x=-3;x<=3;x++) for(int z=-3;z<=3;z++)
                if((rules&2)==0 && candidate(MONUMENTS,seed,new ChunkPos(pos.x()+x,pos.z()+z))) return;
            make(context,chunk,BuiltinStructures.SHIPWRECK);
        }
    }

    private static boolean candidate(RandomSpreadStructurePlacement grid,long seed,ChunkPos pos) {
        return grid.getPotentialStructureChunk(seed,pos.x(),pos.z()).equals(pos);
    }

    private static void make(WorldGenContext context,ChunkAccess chunk,ResourceKey<Structure> key) {
        var level=context.level();
        var access=level.registryAccess();
        var structure=access.lookupOrThrow(Registries.STRUCTURE).getOrThrow(key);
        var source=new FixedBiomeSource(access.lookupOrThrow(Registries.BIOME).getOrThrow(Biomes.DEEP_OCEAN));
        var start=structure.value().generate(structure,level.dimension(),access,context.generator(),source,
            level.getChunkSource().randomState(),level.getStructureManager(),level.getSeed(),
            chunk.getPos(),0,chunk,b->true);
        if(start.isValid()) {
            var bb=start.getBoundingBox();
            if(NativeCanvas.usesNativeTerrain(level,new ChunkPos(bb.minX()>>4,bb.minZ()>>4))
                && NativeCanvas.usesNativeTerrain(level,new ChunkPos(bb.maxX()>>4,bb.maxZ()>>4)))
                chunk.setStartForStructure(structure.value(),start);
        }
    }

    public static boolean ocean(Structure structure, ServerLevel level) {
        var registry=level.registryAccess().lookupOrThrow(Registries.STRUCTURE);
        return structure==registry.getOrThrow(BuiltinStructures.SHIPWRECK).value()
            || structure==registry.getOrThrow(BuiltinStructures.OCEAN_MONUMENT).value();
    }

    private static RandomSource aquaticRandom(long seed) {
        long z=seed+0x9E3779B97F4A7C15L;
        z=(z^(z>>>30))*0xBF58476D1CE4E5B9L;
        z=(z^(z>>>27))*0x94D049BB133111EBL;
        return RandomSource.create(z^(z>>>31));
    }

    public static void decorate(ChunkGenerator generator,WorldGenLevel region,ChunkAccess chunk,
            StructureManager structures) {
        var pos=chunk.getPos();
        if ((NativeCanvas.session().rules&1)!=0 && interior(region.getLevel(),pos)) {
            // Historical aquatic features and salts, placed during FEATURES before lighting.
            var features=region.registryAccess().lookupOrThrow(Registries.PLACED_FEATURE);
            var origin=pos.getWorldPosition();
            long seed=region.getSeed() ^ pos.pack();
            features.getOrThrow(net.minecraft.data.worldgen.placement.AquaticPlacements.SEAGRASS_NORMAL)
                .value().placeWithBiomeCheck(region,generator,aquaticRandom(seed ^ 0x5EA60001L),origin);
            features.getOrThrow(net.minecraft.data.worldgen.placement.AquaticPlacements.KELP_COLD)
                .value().placeWithBiomeCheck(region,generator,aquaticRandom(seed ^ 0x4B454C50L),origin);
        }
        var limit=new BoundingBox(pos.getMinBlockX(),chunk.getMinY()+1,pos.getMinBlockZ(),
            pos.getMaxBlockX(),chunk.getMaxY(),pos.getMaxBlockZ());
        for(var start:structures.startsForStructure(pos,s->ocean(s,region.getLevel()))) {
            if(!interior(region.getLevel(),start.getChunkPos())) continue;
            var random=RandomSource.create(region.getSeed() ^ pos.pack() ^ Long.rotateLeft(start.getChunkPos().pack(),17));
            start.placeInChunk(region,structures,generator,random,limit,pos);
        }
    }
}
