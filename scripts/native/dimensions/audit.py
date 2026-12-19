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
def cells(tag,count):
 import numpy as np
 palette=[str(v['Name']) if count==4096 else str(v) for v in tag['palette']]
 if len(palette)==1:return np.full(count,palette[0],dtype=object)
 bits=max(4 if count==4096 else 1,(len(palette)-1).bit_length())
 shifts=np.arange(64//bits,dtype=np.uint64)*bits
 indices=((np.array(tag['data'],dtype=np.int64).view(np.uint64)[:,None]>>shifts)&((1<<bits)-1)).flatten()[:count]
 return np.asarray(palette,dtype=object)[indices]

import base64,numpy as np
native=world/"oceancanvas-native"
bounds,area,bits,phase,cursor,_,_= (native/"studio/state-v1").read_text().splitlines()
assert phase=="COMPLETE"
mask=int.from_bytes(base64.b64decode(bits),"little")
x0,z0,x1,z1=map(int,area.split())
count=skipped=locks=0
dark=0
for z in range(z0//16,(z1-1)//16+1):
    for x in range(x0//16,(x1-1)//16+1):
        if (x>>5,z>>5)==(-1,-1):
            locks+=1;continue
        if mask>>((z+625)*1250+x+625)&1:
            skipped+=1;continue
        n=chunk("oceancanvas/studio",x,z)
        assert n["Status"]=="minecraft:full" and int(n["isLightOn"])==1,(x,z,n["Status"])
        assert len(n["Heightmaps"])>=4
        count+=1
        sec={int(s["Y"]):s for s in n["sections"]}
        if "SkyLight" not in sec[3]:continue
        a=np.asarray(sec[3]["SkyLight"]).view(np.uint8)
        v=np.stack([a&15,a>>4],axis=1).reshape(16,16,16)
        axis=np.arange(16)
        open_water=((axis[:,None]+z*16>=z0)&(axis[None,:]+x*16>=x0))
        for y in range(4,20):
            if any(str(item["Name"])!="minecraft:air" for item in sec[y]["block_states"]["palette"]):
                open_water &= (cells(sec[y]["block_states"],4096).reshape(16,16,16)=="minecraft:air").all(axis=0)
        b=cells(sec[3]["block_states"],4096).reshape(16,16,16)
        open_water &= np.isin(b[:15],["minecraft:water","minecraft:kelp","minecraft:kelp_plant","minecraft:seagrass","minecraft:tall_seagrass"]).all(axis=0)&(b[15]=="minecraft:air")
        if (v[:,open_water]<axis[:,None]).any():print("dark",x,z)
        dark+=int((v[:,open_water]<axis[:,None]).sum())
print("Studio",count,"full chunks",skipped,"retained",locks,"locked",dark,"dark samples")
assert int(cursor)==count+skipped+locks and dark==0
