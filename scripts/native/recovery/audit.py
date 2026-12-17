"""Read the stopped workflow worlds with nbtlib, independently of the mod."""
from pathlib import Path
import sys, io, zlib, nbtlib
root=Path(".")

def chunk(stage,x,z):
    path=Path(stage)/"world/dimensions/minecraft/overworld/region"/f"r.{x//32}.{z//32}.mca"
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

for lab in sys.argv[1:]:
    start=chunk(lab,-6,0)
    target=chunk(lab,-6,1)
    key="minecraft:shipwreck"
    assert start["structures"]["starts"][key]["Children"]
    for c in (start,target):
        assert 4294967290 in map(int,c["structures"]["References"][key])
    chest=next(e for e in target["block_entities"] if e["id"]=="minecraft:chest")
    assert (chest["x"],chest["y"],chest["z"])==(-93,44,22)
    item=chest["Items"][0]
    assert len(chest["Items"])==1 and item["id"]=="minecraft:diamond" and int(item["Slot"])==0 and item["count"]==7
    print("Shipwreck start, both references, seven diamonds in slot zero, FULL and lit")
    for field,typ,y in [("block_ticks","minecraft:sand",40),("fluid_ticks","minecraft:water",56)]:
        ticks=[t for t in target[field] if t["i"]==typ and (t["x"],t["y"],t["z"])==(-92,y,19)]
        assert len(ticks)==1 and ticks[0]["p"]==1 and 0<ticks[0]["t"]<=30000
        print(field,typ,"priority 1 delay",int(ticks[0]["t"]))
print("RECOVERY PASS")
