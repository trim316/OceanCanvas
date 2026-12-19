"""Compare saved external terrain from same-seed vanilla noise dimensions."""
from pathlib import Path
import nbtlib,sys,zlib,io
world=Path(sys.argv[1])
def chunk(dim,x,z):
    path=world/"dimensions"/dim/"region"/f"r.{x//32}.{z//32}.mca"
    with path.open("rb") as fp:
        fp.seek(4*((z%32)*32+x%32))
        offset=int.from_bytes(fp.read(3),"big")
        assert offset
        fp.seek(offset*4096)
        size=int.from_bytes(fp.read(4),"big")
        assert fp.read(1)==bytes([2])
        return nbtlib.File.parse(io.BytesIO(zlib.decompress(fp.read(size-1))))
a,b=[chunk(d,38,38) for d in ("minecraft/overworld","oceancanvas/studio")]
for value in (a,b):
    assert value["Status"]=="minecraft:full"
    assert int(value["isLightOn"])==1
    assert value["xPos"]==38 and value["zPos"]==38
def raw(n):
    buf=io.BytesIO()
    n.write(buf)
    return buf.getvalue()
for key in a["Heightmaps"]:
    assert raw(a["Heightmaps"][key])==raw(b["Heightmaps"][key]),key
for x,y in zip(a["sections"],b["sections"],strict=True):
    assert x["Y"]==y["Y"]
    for key in ("biomes","block_states","BlockLight","SkyLight"):
        assert (key in x)==(key in y)
        if key in x:assert raw(x[key])==raw(y[key]),(key,x["Y"])
print("Exterior 38 38 identical saved section states, biomes, lighting and",len(a["Heightmaps"]),"heightmaps")
