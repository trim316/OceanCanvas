"""Read the stopped workflow worlds with nbtlib, independently of the mod."""
from pathlib import Path
import sys, io, zlib, nbtlib, struct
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

import hashlib
before,crash,restarted,donor,living=map(Path,sys.argv[1:6])
active=next((crash/"world/oceancanvas-native/maintenance").glob("txn-*/armed")).parent
rolled=restarted/"world/oceancanvas-native/maintenance"/active.name
assert (rolled/"rolled-back").exists() and not (rolled/"armed").exists()
for i,line in enumerate((active/"manifest").read_text().splitlines()):
    sha,path=line.split(" ",1)
    if sha!="-":
        assert hashlib.sha256((active/f"{i}.bak").read_bytes()).hexdigest()==sha
        assert hashlib.sha256((rolled/f"{i}.bak").read_bytes()).hexdigest()==sha
assert any((restarted/"world/oceancanvas-native/maintenance").glob("txn-*/committed"))
def section(n,y):
    return next(t for t in n["sections"] if t["Y"]==y)
for x in range(1,6):
    for z in range(1,6):
        a,b=chunk(restarted,x,z),chunk(donor,x,z)
        for k in b["Heightmaps"]:
            assert list(a["Heightmaps"][k])==list(b["Heightmaps"][k]),(x,z,k)
        for y in range(-4,20):
            for key,n,m in (("block_states",4096,4),("biomes",64,1)):
                av,bv=[unpack(section(t,y),key,n,m) for t in (a,b)]
                assert av==bv,(x,z,y,key)
print("25 FULL lit chunks, 100 heightmaps, 2457600 blocks and 38400 biome cells match with ticks frozen.")
player=nbtlib.load(next((living/"world/players/data").glob("*.dat")))
for key,name,count in [("Inventory","diamond",11),("EnderItems","emerald",8)]:
    assert len(player[key])==1 and player[key][0]["id"]=="minecraft:"+name and player[key][0]["count"]==count
assert player["equipment"]["head"]["id"]=="minecraft:iron_helmet"
print("Inventory, helmet and ender chest match")
seen=[]
for file in (living/"world/dimensions/minecraft/overworld/entities").glob("*.mca"):
    with file.open("rb") as f:
        offsets=[int.from_bytes(f.read(4),"big")>>8 for _ in range(1024)]
        for offset in offsets:
            if not offset:continue
            f.seek(4096*offset)
            size,kind=struct.unpack(">IB",f.read(5))
            assert kind==2
            for e in nbtlib.File.parse(io.BytesIO(zlib.decompress(f.read(size-1))))["Entities"]:
                if list(map(int,e["UUID"]))==[12345,67890,13579,24680]:seen.append(str(e["id"]))
assert seen==["minecraft:pig"]
print("One restored pig with original UUID")
print("TRANSACTION PASS")
