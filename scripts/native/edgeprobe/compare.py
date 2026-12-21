"""Compare decoded block types and biomes of edgeprobe saves from two Minecraft builds."""
import io,struct,sys,zlib
from pathlib import Path
import nbtlib
import numpy as np

def read(lab,x):
    blob=(lab/"world/dimensions/oceancanvas/canvas_ruby/region/r.0.0.mca").read_bytes()
    off=int.from_bytes(blob[x*4:x*4+3],"big")*4096
    assert off>=8192
    length,kind=struct.unpack_from(">IB",blob,off)
    assert kind==2
    return nbtlib.File.parse(io.BytesIO(zlib.decompress(blob[off+5:off+4+length])))

def cells(tag,count):
    palette=[str(v["Name"]) if count==4096 else str(v) for v in tag["palette"]]
    if len(palette)==1:return np.full(count,palette[0],dtype=object)
    bits=max(4 if count==4096 else 1,(len(palette)-1).bit_length())
    shifts=np.arange(64//bits,dtype=np.uint64)*bits
    indices=((np.array(tag["data"],dtype=np.int64).view(np.uint64)[:,None]>>shifts)&((1<<bits)-1)).flatten()[:count]
    return np.asarray(palette,dtype=object)[indices]

for x in range(6):
    a,b=[read(Path(lab),x) for lab in sys.argv[1:]]
    assert a["Status"]==b["Status"]=="minecraft:full"
    assert a["isLightOn"] and b["isLightOn"]
    assert a["structures"]==b["structures"]
    changes=0
    types=set()
    for s,t in zip(a["sections"],b["sections"],strict=True):
        assert s["Y"]==t["Y"]
        if "block_states" not in s:continue
        assert np.array_equal(cells(s["biomes"],64),cells(t["biomes"],64))
        u,v=cells(s["block_states"],4096),cells(t["block_states"],4096)
        changes+=int((u!=v).sum())
        types.update(u[u!=v])
        types.update(v[u!=v])
    print("chunk",x,0,"heightmaps equal",a["Heightmaps"]==b["Heightmaps"],"type changes",changes,sorted(types))
