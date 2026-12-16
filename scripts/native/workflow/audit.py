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

def palette(data):
    return {str(b["Name"]) for section in data["sections"] if section["Y"]==3
            for b in section["block_states"]["palette"]}

starts=[]
for x in range(-8,8):
    for z in range(-8,8):
        for k,value in chunk("fresh",x,z)["structures"]["starts"].items():
            if value["id"]=="INVALID":continue
            assert (x<0 and k=="minecraft:ocean_ruin_cold") or (x>=0 and k=="minecraft:shipwreck")
            starts.append((x,z,k))
assert any(s[2]=="minecraft:ocean_ruin_cold" for s in starts)
print("Interior starts",starts)
for stage in ("fresh","mixed","back"):
    for x,z in ((3,3),(3,4),(4,3),(4,4),(-2,-5),(-1,-5),(2,3)):
        p=palette(chunk(stage,x,z))
        if stage=="mixed" and x>=3:assert "minecraft:stone" in p
        else:assert "minecraft:water" in p and "minecraft:stone" not in p
    print(stage,"7 full lit chunks including adjacent control and expected palettes")
print("AUDIT PASS")
