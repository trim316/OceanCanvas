from anvil_probe import Path,read,zlib
from collections import Counter
def starts(size):
 result={}
 root=Path(f'D:/OCcert{size}Rim/world/dimensions/minecraft/overworld/region')
 for file in root.glob('*.mca'):
  _,rx,rz,_=file.name.split('.')
  data=file.read_bytes()
  for i in range(1024):
   x,z=int(rx)*32+i%32,int(rz)*32+i//32
   if not (-117<=x<117 and -117<=z<117):continue
   offset=int.from_bytes(data[i*4:i*4+3],'big')*4096
   assert offset
   length=int.from_bytes(data[offset:offset+4],'big')
   if b'Children' not in zlib.decompress(data[offset+5:offset+4+length]):continue
   for k,v in read(root,x,z)['structures']['starts'].items():
    if 'Children' in v:result[x,z,k]=[tuple(map(int,t['BB'])) for t in v['Children']]
 print(size,Counter(k for x,z,k in result),flush=True)
 return result
a,b=starts(4000),starts(5000)
assert a and a==b
print('PASS identical starts and piece bounds')
