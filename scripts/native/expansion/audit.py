"""Offline check of the 500 to 890x500 fixture. Requires nbtlib and closed saves."""
from pathlib import Path
import io,sys,zlib,struct,json
import nbtlib

def read(root,x,z):
    path=root/'dimensions/minecraft/overworld/region'/f'r.{x//32}.{z//32}.mca'
    with path.open('rb') as stream:
        stream.seek(4*(x%32+32*(z%32)))
        offset=int.from_bytes(stream.read(3),'big')
        if not offset:return None
        stream.seek(4096*offset)
        size,kind=struct.unpack('>IB',stream.read(5))
        assert kind==2
        return nbtlib.File.parse(io.BytesIO(zlib.decompress(stream.read(size-1))))

def terrain(n):
    return [(int(s['Y']),str(s.get('block_states')),str(s.get('biomes'))) for s in n['sections'] if 'block_states' in s]

if __name__=='__main__':
    assert __debug__
    old,world=map(Path,sys.argv[1:3])
    native=world/'oceancanvas-native'
    expansion=native/'expansion-1'
    assert (native/'protected.regions').read_text().strip()=='0 0'
    assert (expansion/'creation.saved').read_bytes()==(expansion/'creation.intent').read_bytes()
    mask=int.from_bytes((expansion/'targets.bin').read_bytes(),'little')
    assert mask.bit_count()==320
    checked=preserved=columns=0
    for x in range(16,40):
        for z in range(-16,16):
            target=(x>=32 or (x>=28 and z<0))
            assert bool((mask>>((z+625)*1250+x+625))&1)==target
            if x==16:
                a,b=read(old,x,z),read(world,x,z)
                assert a['Status']==b['Status']=='minecraft:full'
                assert terrain(a)==terrain(b),(x,z)
                preserved+=1
            if not target:continue
            n=read(world,x,z)
            assert n['Status']=='minecraft:full' and n['isLightOn']
            assert (n['xPos'],n['zPos'])==(x,z)
            assert any('SkyLight' in s for s in n['sections'])
            if -15<=z<15:
                sea=next(s for s in n['sections'] if s['Y']==3)
                assert 'minecraft:ocean' in sea['biomes']['palette']
            for i in range(256):
                if not -250<=16*z+i//16<250:continue
                for name,expected in [('OCEAN_FLOOR',40),('WORLD_SURFACE',62),('MOTION_BLOCKING',62),('MOTION_BLOCKING_NO_LEAVES',62)]:
                    word=int(n['Heightmaps'][name][i//7])
                    assert ((word>>(9*(i%7)))&511)-65==expected,(x,z,i,name)
                columns+=1
            checked+=1
    assert checked==320 and preserved==32
    print('PASS targets',checked,'heightmap columns',columns,'preserved full rim',preserved,'locked targets',0)
