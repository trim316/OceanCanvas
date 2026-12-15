"""Compare all non-canvas blocks and shared/exterior biome cells in the 500-block stage."""
import io,sys,struct,zlib
from pathlib import Path
import numpy as np
import nbtlib
from collections import Counter
from functools import lru_cache

@lru_cache(None)
def region(root,x,z):
 return (Path(root)/'dimensions/minecraft/overworld/region'/f'r.{x}.{z}.mca').read_bytes()

def sections(root,x,z):
 b=region(root,x//32,z//32)
 index=4*((x&31)+32*(z&31))
 off=int.from_bytes(b[index:index+3],'big')*4096
 length,kind=struct.unpack_from('>IB',b,off)
 assert off>=8192 and kind==2
 n=nbtlib.File.parse(io.BytesIO(zlib.decompress(b[off+5:off+length+4])))
 assert (n['xPos'],n['zPos'])==(x,z) and n['isLightOn'] and n['Status']=='minecraft:full'
 return {int(s['Y']):s for s in n['sections'] if 'block_states' in s}

def cells(tag,count):
 names=np.asarray([str(v) for v in tag['palette']],dtype=object)
 if len(names)==1:return np.full(count,names[0],dtype=object)
 bits=max(4 if count==4096 else 1,(len(names)-1).bit_length())
 shifts=np.arange(64//bits,dtype=np.uint64)*bits
 indices=((np.array(tag['data'],dtype=np.int64).view(np.uint64)[:,None]>>shifts)&((1<<bits)-1)).flatten()[:count]
 return names[indices]

diff=Counter()
by_type=Counter()
changed_chunks=set()
total=Counter()
for x in range(-16,16):
 for z in range(-16,16):
  if not ({x,z}&{-16,15}):continue
  a,b=[sections(r,x,z) for r in sys.argv[1:]]
  assert a.keys()==b.keys() and len(a)==24
  inside=lambda axis: (axis>=-250)&(axis<250)
  core=inside(z*16+np.arange(16)[:,None])&inside(x*16+np.arange(16)[None,:])
  quart=core.reshape(4,4,4,4).all(axis=(1,3))
  for y in a:
   for key,side,mask in [('block_states',16,core),('biomes',4,quart)]:
    u,v=[cells(s[y][key],side**3).reshape(side,side,side)[:,~mask] for s in (a,b)]
    total[key]+=u.size
    changed=u!=v
    for before,after in zip(u[changed],v[changed]):
     diff[(key,before,after)]+=1
     changed_chunks.add((x,z))
     by_type[key,before.split("minecraft:")[-1].split("'")[0],after.split("minecraft:")[-1].split("'")[0]]+=1
print('Compared',total,'different',sum(diff.values()))
print(len(changed_chunks),"chunks",by_type.most_common(15))
print("biome differences",sum(n for (key,_,_),n in diff.items() if key=='biomes'))
