"""Read-only checks for freshly completed centered native worlds. Use Python 3.12 and nbtlib.
Usage: python check_native_save.py WORLD SIZE GENERATION_LOG
Checks serialized signatures for all chunks and parses samples and structure starts.
"""
import io
import re
import struct
import sys
import zlib
from collections import Counter
from pathlib import Path
import nbtlib

if not __debug__:
    raise RuntimeError("Run without -O so all integrity checks execute")
size=int(sys.argv[2])
if size<32 or size>20000 or size%32:
    raise ValueError("Expected an aligned native size")
radius=size//32
root=Path(sys.argv[1])/'dimensions/minecraft/overworld/region'
log=Path(sys.argv[3]).read_text(errors='replace')
expected=(size//16)**2
assert f'OC finished COMPLETE {expected}/{expected} queued=0' in log
spawners={(int(x)//16,int(z)//16) for x,y,z in re.findall(r'Failed to fetch mob spawner entity at \((-?\d+), (-?\d+), (-?\d+)\)',log)}
reads={(int(x),int(z)) for x,z in re.findall(r'(?:reading from|generating) chunk \[(-?\d+), (-?\d+)\]',log)}
warnings={p for p in reads|spawners if min(p)>=-radius and max(p)<radius}
print('Checking worldgen diagnostics',len(warnings),'inside',len((reads|spawners)-warnings),'outside',flush=True)
touched=set()
ocean=b'biomes\t\x00\x07palette\x08\x00\x00\x00\x01\x00\x0fminecraft:ocean\x00'
starts=Counter()
count=0
sample=0
for rz in range(-radius//32, (radius-1)//32+1):
 for rx in range(-radius//32,(radius-1)//32+1):
  blob=(root/f'r.{rx}.{rz}.mca').read_bytes()
  for k in range(1024):
   x=rx*32+k%32
   z=rz*32+k//32
   if min(x,z)<-radius or max(x,z)>=radius:continue
   off=int.from_bytes(blob[k*4:k*4+3],'big')*4096
   assert off>=8192,(x,z,off)
   length,kind=struct.unpack_from('>IB',blob,off)
   assert kind==2,(x,z,kind)
   data=zlib.decompress(blob[off+5:off+4+length])
   assert b'\x00\x06Status\x00\x0eminecraft:full' in data and b'\x00\x09isLightOn\x01' in data,(x,z,'status')
   assert data.count(ocean)==24,(x,z,'biomes',data.count(ocean))
   assert b'\x03\x00\x04xPos'+struct.pack('>i',x) in data and b'\x03\x00\x04zPos'+struct.pack('>i',z) in data,(x,z,'position')
   assert all(b'\x0c'+len(t).to_bytes(2,'big')+t+b'\x00\x00\x00\x25' in data for t in (b'WORLD_SURFACE',b'MOTION_BLOCKING',b'MOTION_BLOCKING_NO_LEAVES',b'OCEAN_FLOOR')),(x,z,'heightmaps')
   count+=1
   if (x,z) in warnings or b'\x00\x08Children' in data or (x%32==12 and z%32==15):
    n=nbtlib.File.parse(io.BytesIO(data))
    for key,v in n['structures']['starts'].items():
     if 'Children' in v:starts[key]+=1
    if (x,z) in warnings:
     assert not n['block_entities'],(x,z,'block entity')
     for s in n['sections']:
      for b in s.get('block_states',{}).get('palette',[]):
       assert b['Name'] in {'minecraft:air','minecraft:water','minecraft:sand','minecraft:bedrock','minecraft:stone','minecraft:kelp','minecraft:kelp_plant','minecraft:seagrass','minecraft:tall_seagrass'},(x,z,b)
     touched.add((x,z))
    if not n['structures']['References']:
     section=next(s for s in n['sections'] if s['Y']==3)
     assert int(section['SkyLight'][15*128+68])&15==15 and int(section['SkyLight'][2*128+68])&15<15,(x,z,'skylight')
     sample+=1
 if rz%8==0: print('Checked', count,flush=True)
assert count==4*radius*radius and warnings==touched
print('PASS',count,'FULL, lit, coordinates, 24 ocean palettes and 4 heightmaps per chunk')
print('Sky samples',sample,'worldgen diagnostic chunks cleared',sorted(touched))
print('Structure records',starts)
