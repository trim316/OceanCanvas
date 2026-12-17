"""Read the stopped workflow worlds with nbtlib, independently of the mod."""
from pathlib import Path
import sys, io, zlib, nbtlib
root=Path(sys.argv[1])

def chunk(stage,x,z):
    path=root/stage/"world/dimensions/minecraft/overworld/region"/f"r.{x//32}.{z//32}.mca"
    with path.open("rb") as f:
        f.seek(4*((x%32)+(z%32)*32))
        location=int.from_bytes(f.read(3),"big")
        assert location>=2
        f.seek(location*4096)
        size=int.from_bytes(f.read(4),"big")
        assert f.read(1)==bytes([2])
        data=nbtlib.File.parse(io.BytesIO(zlib.decompress(f.read(size-1))))
        assert (data["xPos"],data["zPos"])==(x,z)
        assert data["Status"]=="minecraft:full" and data["isLightOn"]
        assert len(data["Heightmaps"])>=4
        return data

for stage,typ in [("warm","ocean_ruin_warm"),("portal","ruined_portal_ocean"),("ship","shipwreck"),("monument","monument")]:
    table={(x,z):chunk(stage,x,z) for x in range(-12,12) for z in range(-12,12)}
    starts=pieces=refs=loot=0
    for (x,z),n in table.items():
        if not (-8<=x<8 and -8<=z<8):continue
        for key,val in n["structures"]["starts"].items():
            if val["id"]=="INVALID":continue
            assert key=="minecraft:"+typ and val["Children"]
            starts+=1
            packed=(x&0xffffffff)|((z&0xffffffff)<<32)
            covered=set()
            for piece in val["Children"]:
                pieces+=1
                a,b,c,u,v,w=map(int,piece["BB"])
                for i in range(a//16,u//16+1):
                    for j in range(c//16,w//16+1):
                        if (i,j) in covered:continue
                        covered.add((i,j))
                        target=table[i,j]
                        assert packed in [int(t)&0xffffffffffffffff for t in target["structures"]["References"][key]],(stage,x,z,i,j)
                        refs+=1
                        loot+=sum("LootTable" in t for t in target["block_entities"])
    assert starts
    print(stage,starts,"starts",pieces,"pieces",refs,"referenced chunks",loot,"loot tags")
print("STRUCTURE PASS")
