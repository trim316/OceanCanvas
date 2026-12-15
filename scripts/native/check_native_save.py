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
if size<32 or size>20000 or size%2:
    raise ValueError("Expected an even native size")
radius=(size+31)//32
root=Path(sys.argv[1])/'dimensions/minecraft/overworld/region'
log=Path(sys.argv[3]).read_text(errors='replace')
expected=(2*radius)**2
assert f'OC finished COMPLETE {expected}/{expected} queued=0' in log
spawners={(int(x)//16,int(z)//16) for x,y,z in re.findall(r'Failed to fetch mob spawner entity at \((-?\d+), (-?\d+), (-?\d+)\)',log)}
reads={(int(x),int(z)) for x,z in re.findall(r'(?:reading from|generating) chunk \[(-?\d+), (-?\d+)\]',log)}
warnings={p for p in reads|spawners if min(p)>=-radius and max(p)<radius}
print('Checking worldgen diagnostics',len(warnings),'inside',len((reads|spawners)-warnings),'outside',flush=True)
touched=set()
ocean=b'biomes\t\x00\x07palette\x08\x00\x00\x00\x01\x00\x0fminecraft:ocean\x00'
def cells(tag,count):
 import numpy as np
 palette=[str(v['Name']) if count==4096 else str(v) for v in tag['palette']]
 if len(palette)==1:return np.full(count,palette[0],dtype=object)
 bits=max(4 if count==4096 else 1,(len(palette)-1).bit_length())
 shifts=np.arange(64//bits,dtype=np.uint64)*bits
 indices=((np.array(tag['data'],dtype=np.int64).view(np.uint64)[:,None]>>shifts)&((1<<bits)-1)).flatten()[:count]
 return np.asarray(palette,dtype=object)[indices]

def edge(n,x,z):
 import numpy as np
 half=size//2
 axis=np.arange(16)
 inside=lambda a:(a>=-half)&(a<half)
 mask=inside(z*16+axis[:,None])&inside(x*16+axis[None,:])
 qmask=mask.reshape(4,4,4,4).all(axis=(1,3))
 assert 0<mask.sum()<256
 checked=0
 for section in n['sections']:
  start=int(section['Y'])*16
  if start< -64 or start>=320:continue
  states=cells(section['block_states'],4096).reshape(16,16,16)[:,mask]
  expected=np.asarray(['minecraft:'+('bedrock' if y==-64 else 'stone' if y<40 else 'sand' if y==40 else 'water' if y<=62 else 'air') for y in range(start,start+16)])
  assert np.all(states==expected[:,None]),(x,z,start,'masked terrain')
  biomes=cells(section['biomes'],64).reshape(4,4,4)
  assert np.all(biomes[:,qmask]=='minecraft:ocean'),(x,z,start,'masked biome')
  checked+=1
 assert checked==24
 for tag in n['block_entities']:
  assert not (inside(int(tag['x'])) and inside(int(tag['z']))),(x,z,'stale entity')
 return int(mask.sum())

covered=0
partial=0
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
   boundary=size%32!=0 and (x in (-radius,radius-1) or z in (-radius,radius-1))
   if boundary:
    covered+=edge(nbtlib.File.parse(io.BytesIO(data)),x,z)
    partial+=1
   else:
    assert data.count(ocean)==24,(x,z,'biomes',data.count(ocean))
    covered+=256
   assert b'\x03\x00\x04xPos'+struct.pack('>i',x) in data and b'\x03\x00\x04zPos'+struct.pack('>i',z) in data,(x,z,'position')
   assert all(b'\x0c'+len(t).to_bytes(2,'big')+t+b'\x00\x00\x00\x25' in data for t in (b'WORLD_SURFACE',b'MOTION_BLOCKING',b'MOTION_BLOCKING_NO_LEAVES',b'OCEAN_FLOOR')),(x,z,'heightmaps')
   count+=1
   if (x,z) in warnings or b'\x00\x08Children' in data or (x%32==12 and z%32==15):
    n=nbtlib.File.parse(io.BytesIO(data))
    for key,v in n['structures']['starts'].items():
     if 'Children' in v:starts[key]+=1
    if boundary:
     if (x,z) in warnings:touched.add((x,z))
     continue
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
assert covered==size*size
print('PASS',count,'FULL, lit, coordinates, ocean cells and 4 heightmaps;',partial,'masked chunks;',covered,'columns')
print('Sky samples',sample,'worldgen diagnostic chunks cleared',sorted(touched))
print('Structure records',starts)
