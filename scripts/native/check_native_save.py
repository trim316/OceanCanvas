"""Read-only checks for freshly completed centered native worlds. Use Python 3.12 and nbtlib.
Usage: python check_native_save.py WORLD SIZE GENERATION_LOG [--studio | --ruby]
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
ruby=sys.argv[4:]==["--ruby"]
studio=ruby or sys.argv[4:]==["--studio"]
key="canvas_ruby" if ruby else "studio"
label="canvas_ruby" if ruby else "Studio"
root=Path(sys.argv[1])/(f"dimensions/oceancanvas/{key}/region" if studio else "dimensions/minecraft/overworld/region")
log=Path(sys.argv[3]).read_text(errors='replace')
expected=(2*radius)**2
mask=None
if studio:
    import hashlib
    state=(Path(sys.argv[1])/f"oceancanvas-native/{key}/state-v1").read_text()
    body,signature=state.rsplit("\n",1)
    assert hashlib.sha256(body.encode()).hexdigest()==signature
    original,bounds,excluded,phase,cursor,delta=body.split("\n")
    r=size//2
    assert original==bounds==f"{-r} {-r} {r} {r}"
    assert excluded=="" and phase=="COMPLETE" and int(cursor)==expected and delta=="-"
    assert f"{label} COMPLETE {expected}/{expected} queued=0 bounds={bounds} retained=0 locks=0" in log
elif len(sys.argv)>4:
    # Audit an expansion against its own durable target set. Parent terrain has
    # its own evidence and may intentionally include saved vanilla or player edits.
    import hashlib,uuid
    directory=Path(sys.argv[1])/'oceancanvas-native'/('expansion-'+str(int(sys.argv[4])))
    receipt=(directory/'creation.saved').read_bytes()
    assert receipt==(directory/'creation.intent').read_bytes()
    assert str(uuid.UUID(bytes=receipt[4:20])) in log
    mask=(directory/'targets.bin').read_bytes()
    digest=hashlib.md5(mask).digest()
    assert str(uuid.UUID(bytes=digest,version=3))==(directory/'targets.id').read_text()
    expected=sum(byte.bit_count() for byte in mask)
    assert size%32==0 and expected>0
    print("Expansion targets",expected,"SHA256",hashlib.sha256(mask).hexdigest())
def included(x,z):
    if mask is None:return True
    key=(z+625)*1250+x+625
    return key//8<len(mask) and bool(mask[key//8] & (1<<(key%8)))

if not studio: assert f'OC finished COMPLETE {expected}/{expected} queued=0' in log
spawners={(int(x)//16,int(z)//16) for x,y,z in re.findall(r'Failed to fetch mob spawner entity at \((-?\d+), (-?\d+), (-?\d+)\)',log)}
reads={(int(x),int(z)) for x,z in re.findall(r'(?:reading from|generating) chunk \[(-?\d+), (-?\d+)\]',log)}
warnings={p for p in reads|spawners if min(p)>=-radius and max(p)<radius and included(*p)}
print('Checking worldgen diagnostics',len(warnings),'inside',len((reads|spawners)-warnings),'outside',flush=True)
touched=set()
ocean=b'biomes\t\x00\x07palette\x08\x00\x00\x00\x01\x00\x0fminecraft:ocean\x00'
def state_name(v):
 if isinstance(v,str):return str(v)
 for key in ('Name','id',''):
  if key in v:return str(v[key])
 raise ValueError('Unknown palette entry')
def cells(tag,count,biome=False):
 import numpy as np
 palette=[state_name(v) if count==4096 and not biome else str(v) for v in tag['palette']]
 if len(palette)==1:return np.full(count,palette[0],dtype=object)
 bits=max(4 if count==4096 and not biome else 1,(len(palette)-1).bit_length())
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
  if 'status' in n:
   biomes=cells(section['biomes'],4096,True).reshape(16,16,16)
   qmask=mask
  else:biomes=cells(section['biomes'],64).reshape(4,4,4)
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
direct=0
fallback=0
shadowed=0
# Direct open water attenuates by one per block from sky level 15 at Y=63.
# A packed byte holds two adjacent 4-bit values. The exact section signature
# verifies all 4,096 sky values. Other sections need a physical column scan.
sky_signature=b'\x07\x00\x08SkyLight\x00\x00\x08\x00'+b''.join(bytes([y*17])*128 for y in range(16))
from functools import lru_cache
@lru_cache(maxsize=32)
def adjacent_light(x,z):
 with (root/f'r.{x//32}.{z//32}.mca').open('rb') as f:
  f.seek(4*(x%32+32*(z%32)))
  off=int.from_bytes(f.read(3),'big')*4096
  assert off>=8192,(x,z,'missing light neighbor')
  f.seek(off)
  length,kind=struct.unpack('>IB',f.read(5))
  assert kind==2
  n=nbtlib.File.parse(io.BytesIO(zlib.decompress(f.read(length-1))))
  return {int(t['Y']):bytes(t['SkyLight']) for t in n['sections'] if 'SkyLight' in t}
def saved_light(x,y,z):
 a=adjacent_light(x//16,z//16).get(y//16)
 if a is None:return 0  # No credit for an omitted neighboring light array
 return (a[(y%16)*128+(z%16)*8+(x%16)//2]>>(4*(x%2)))&15
spill=0
def verify_sky(n,x,z):
 global spill
 import numpy as np
 sec={int(s['Y']):s for s in n['sections']}
 light=sec[3].get('SkyLight')
 assert light is not None and len(light)==2048,(x,z,'no sky data')
 a=np.asarray(light).view(np.uint8)
 v=np.stack([a&15,a>>4],axis=1).reshape(16,16,16)
 axis=np.arange(16)
 inside=lambda a:(a>=-size//2)&(a<size//2)
 mask=inside(z*16+axis[:,None])&inside(x*16+axis[None,:])
 # Compare only open columns, including the selected part of mixed boundary chunks.
 b=cells(sec[3]['block_states'],4096).reshape(16,16,16)
 water=np.isin(b[:15],['minecraft:water','minecraft:kelp','minecraft:kelp_plant','minecraft:seagrass','minecraft:tall_seagrass'])
 open_water=mask & water.all(axis=0) & (b[15]=='minecraft:air')
 for y in range(4,20):
  if any(state_name(item)!='minecraft:air' for item in sec[y]['block_states']['palette']):
   open_water &= (cells(sec[y]['block_states'],4096).reshape(16,16,16)=='minecraft:air').all(axis=0)
 assert np.all(v[:,open_water]>=axis[:,None]),(x,z,'dark open water')
 # Extra light in water must have a brighter adjacent source, including
 # across chunk borders. The increasing chain cannot cycle.
 for dy,dz,dx in np.argwhere((v>axis[:,None,None])&open_water):
  X,Y,Z=x*16+int(dx),48+int(dy),z*16+int(dz)
  source=max(saved_light(X+i,Y+j,Z+k) for i,j,k in
             ((1,0,0),(-1,0,0),(0,1,0),(0,-1,0),(0,0,1),(0,0,-1)))
  # Historical OceanCanvasSkyPropagationOracle (940ce62) requires
  # a predecessor at least one level brighter. A brighter exterior
  # block can have a different face shape from open water.
  assert int(v[dy,dz,dx])+1<=source,(X,Y,Z,'unsupported sky',v[dy,dz,dx],source)
  spill+=1
 return int(mask.sum()-open_water.sum())
for rz in range(-radius//32, (radius-1)//32+1):
 for rx in range(-radius//32,(radius-1)//32+1):
  blob=(root/f'r.{rx}.{rz}.mca').read_bytes()
  for k in range(1024):
   x=rx*32+k%32
   z=rz*32+k//32
   if min(x,z)<-radius or max(x,z)>=radius:continue
   if not included(x,z):continue
   off=int.from_bytes(blob[k*4:k*4+3],'big')*4096
   assert off>=8192,(x,z,off)
   length,kind=struct.unpack_from('>IB',blob,off)
   assert kind==2,(x,z,kind)
   data=zlib.decompress(blob[off+5:off+4+length])
   assert any(k+b'\x00\x0eminecraft:full' in data for k in (b'\x00\x06Status',b'\x00\x06status')) and b'\x00\x09isLightOn\x01' in data,(x,z,'status')
   boundary=size%32!=0 and (x in (-radius,radius-1) or z in (-radius,radius-1))
   if boundary:
    covered+=edge(nbtlib.File.parse(io.BytesIO(data)),x,z)
    partial+=1
   else:
    assert data.count(ocean)==24,(x,z,'biomes',data.count(ocean))
    covered+=256
   assert b'\x03\x00\x04xPos'+struct.pack('>i',x) in data and b'\x03\x00\x04zPos'+struct.pack('>i',z) in data,(x,z,'position')
   assert all(b'\x0c'+len(t).to_bytes(2,'big')+t+b'\x00\x00\x00\x25' in data for t in (b'WORLD_SURFACE',b'MOTION_BLOCKING',b'MOTION_BLOCKING_NO_LEAVES',b'OCEAN_FLOOR')),(x,z,'heightmaps')
   if sky_signature in data:
    direct+=1
   else:
    shadowed+=verify_sky(nbtlib.File.parse(io.BytesIO(data)),x,z)
    fallback+=1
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
       assert state_name(b) in {'minecraft:air','minecraft:water','minecraft:sand','minecraft:bedrock','minecraft:stone','minecraft:kelp','minecraft:kelp_plant','minecraft:seagrass','minecraft:tall_seagrass'},(x,z,b)
     touched.add((x,z))
    if not n['structures']['References']:
     section=next(s for s in n['sections'] if s['Y']==3)
     assert int(section['SkyLight'][15*128+68])&15==15 and int(section['SkyLight'][2*128+68])&15<15,(x,z,'skylight')
     sample+=1
 if rz%8==0: print('Checked', count,flush=True)
assert count==expected and warnings==touched
assert covered==(size*size if mask is None else expected*256)
print('PASS',count,'FULL, lit, coordinates, ocean cells and 4 heightmaps;',partial,'masked chunks;',covered,'columns')
print('Open-water sky profiles checked',covered-shadowed,'structure or obstructed columns excluded',shadowed,'uniform chunks',direct,'decoded chunks',fallback)
print('Sky samples',sample,'worldgen diagnostic chunks cleared',sorted(touched))
print('Structure records',starts)

print('Verified lateral sky cells',spill)
