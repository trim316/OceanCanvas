from anvil_probe import Path,read
from collections import Counter
from PIL import Image
import numpy as np
lab=Path('D:/OCGate55')
a=np.asarray(Image.open(lab/'render/OceanProbe_Out.png'))
print(a.shape,a.min(),a.max())
root=lab/'export/OCProbe/region'
field=np.zeros((128,128),dtype='uint8')
def cells(tag,count):
 import numpy as np
 palette=[str(v['Name']) if count==4096 else str(v) for v in tag['palette']]
 if len(palette)==1:return np.full(count,palette[0],dtype=object)
 bits=max(4 if count==4096 else 1,(len(palette)-1).bit_length())
 shifts=np.arange(64//bits,dtype=np.uint64)*bits
 indices=((np.array(tag['data'],dtype=np.int64).view(np.uint64)[:,None]>>shifts)&((1<<bits)-1)).flatten()[:count]
 return np.asarray(palette,dtype=object)[indices]

c=Counter()
for x in range(8):
 for z in range(8):
  n=read(root,x,z)
  assert (n['xPos'],n['zPos'])==(x,z)
  for t in n['sections']:
   y=int(t['Y'])*16
   if not (32<=y<128) or 'block_states' not in t:continue
   arr=cells(t['block_states'],4096).reshape(16,16,16)
   c.update(arr.flatten())
   for dy in range(16):
    valid=np.isin(arr[dy],['minecraft:'+v for v in 'stone dirt diorite andesite granite gravel grass_block sand coal_ore copper_ore iron_ore emerald_ore'.split()])
    field[16*z:16*z+16,16*x:16*x+16][valid]=y+dy
assert a.shape==(512,512) and field.min()>=41 and field.max()<=106
print('height range',field.min(),field.max())
corr=(np.corrcoef(field.flatten(),a.reshape(128,4,128,4).mean((1,3)).flatten())[0,1])
assert corr>.99
print('height correlation',corr)
out=lab/'surface.bin'
if out.exists(): assert out.read_bytes()==field.tobytes()
else: out.write_bytes(field.tobytes())
