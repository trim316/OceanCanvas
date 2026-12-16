from pathlib import Path
import sys,io,zlib,struct

import nbtlib
def read(root,x,z):
 p=root/f'r.{x//32}.{z//32}.mca'
 with p.open('rb') as f:
  f.seek(4*((x%32)+(z%32)*32))
  offset=int.from_bytes(f.read(3),'big')
  if not offset:return None
  f.seek(offset*4096)
  size,kind=struct.unpack('>IB',f.read(5))
  assert kind==2,kind
  return nbtlib.File.parse(io.BytesIO(zlib.decompress(f.read(size-1))))
