"""Inspect all blocks at reported sculk diagnostic coordinates after the dedicated server exits."""
from pathlib import Path
import sys, io, struct, re, zlib
import nbtlib
import numpy as np

lab=Path(sys.argv[1])
log=(lab/"scale.log").read_text(errors="replace")
assert "BUILD SUCCESSFUL" in log
lines=[line for line in log.splitlines() if "Detected unsafe terrain read" in line]
positions={(int(x),int(z)) for line in lines for x,z in re.findall(r'(?:reading from|generating) chunk \[(-?\d+), (-?\d+)\]',line)}
print(len(lines),"read diagnostics",sorted(positions))
if sys.argv[2:]==["--regression"]:
    positions.update({(-624,307),(-624,308),(-622,307),(-374,624),(-373,624),(-374,626)})
    print("Including V1.17 sculk locations")
for scope in ("studio","canvas_ruby"):
    root=lab/"world/dimensions/oceancanvas"/scope/"region"
    for x,z in sorted(positions):
        if not (-625<=x<625 and -625<=z<625):
            print(scope,x,z,"outside canvas, vanilla terrain")
            continue
        region=(root/f"r.{x//32}.{z//32}.mca").read_bytes()
        ix=(z%32*32+x%32)*4
        offset=int.from_bytes(region[ix:ix+3],"big")*4096
        length,kind=struct.unpack_from(">IB",region,offset)
        assert kind==2 and offset>=8192
        n=nbtlib.File.parse(io.BytesIO(zlib.decompress(region[offset+5:offset+4+length])))
        assert not n["block_entities"] and n["Status"]=="minecraft:full" and n["isLightOn"]
        sections={int(s["Y"]):s for s in n["sections"]}
        for sy in range(-4,20):
            section=sections[sy]
            assert list(section["biomes"]["palette"])==["minecraft:ocean"]
            tag=section["block_states"]
            palette=np.array([str(k["Name"]).removeprefix("minecraft:") for k in tag["palette"]])
            bits=max(4,(len(palette)-1).bit_length())
            if len(palette)==1:
                blocks=np.full((16,256),palette[0],dtype=object)
            else:
                words=np.array(tag["data"],dtype=np.int64).view(np.uint64)
                shifts=np.arange(64//bits,dtype=np.uint64)*bits
                idx=((words[:,None]>>shifts)&((1<<bits)-1)).flatten()[:4096]
                blocks=palette[idx].reshape(16,256)
            for layer,row in enumerate(blocks):
                y=sy*16+layer
                expected={"bedrock"} if y==-64 else {"stone"} if y<40 else {"sand"} if y==40 else {"water","kelp","kelp_plant","seagrass","tall_seagrass"} if y<=62 else {"air"}
                assert set(row)<=expected,(scope,x,z,y,set(row))
        print(scope,x,z,"PASS 98304 blocks")
