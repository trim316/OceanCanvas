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

def unpack(section,key,count,minimum):
    store=section[key]
    palette=[str(entry) for entry in store["palette"]]
    if len(palette)==1:return [palette[0]]*count
    bits=max(minimum,(len(palette)-1).bit_length())
    per=64//bits
    return [palette[(int(store["data"][i//per])>>((i%per)*bits))&((1<<bits)-1)] for i in range(count)]

for x,z in [(3,3),(3,4),(4,3),(4,4),(2,3)]:
    current=chunk(sys.argv[1],x,z)
    expected=chunk(sys.argv[2 if x!=2 else 3],x,z)
    for k in expected["Heightmaps"]:
        assert list(current["Heightmaps"][k])==list(expected["Heightmaps"][k]),(x,z,k)
    for y in range(-4,20):
        a,b=(next(s for s in n["sections"] if int(s["Y"])==y) for n in (current,expected))
        for key,count,minimum in [("biomes",64,1),("block_states",4096,4)]:
            av=unpack(a,key,count,minimum)
            bv=unpack(b,key,count,minimum)
            assert av==bv,(x,z,y,key,next((m,n) for m,n in zip(av,bv) if m!=n))
    print(x,z,"98304 states 1536 biomes 4 heightmaps FULL lit")
print("TRANSFER PASS")
