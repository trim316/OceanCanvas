"""Compare the stage-two 20k mask with the stopped 890 by 500 parent independently."""
from pathlib import Path
import hashlib
import sys

def verify(before,after):
    assert __debug__
    parent=before/'oceancanvas-native'
    native=after/'oceancanvas-native'
    for name in ('creation.saved','protected.regions','expand-1.txt','expansion-1/targets.bin',
                 'expansion-1/creation.saved','projects-v1.json'):
        assert (parent/name).read_bytes()==(native/name).read_bytes(),name
    saved=set()
    for kind in ('region','entities','poi'):
        for path in (before/'dimensions/minecraft/overworld'/kind).glob('r.*.*.mca'):
            x,z=map(int,path.name.split('.')[1:3])
            with path.open('rb') as f:header=f.read(4096)
            if not header:continue
            assert len(header)==4096
            for i in range(1024):
                if header[4*i:4*i+4]!=bytes(4):saved.add((32*x+i%32,32*z+i//32))
    locks={tuple(map(int,s.split())) for s in (parent/'protected.regions').read_text().splitlines() if s}
    targets=(native/'expansion-2/targets.bin').read_bytes()
    stats=dict(parent=0,locked=0,saved=0,new=0)
    for z in range(-625,625):
        for x in range(-625,625):
            key=(z+625)*1250+x+625
            flag=bool(targets[key//8]&(1<<(key%8)))
            kind=('parent' if -16<=x<40 and -16<=z<16 else
                  'locked' if (x//32,z//32) in locks else
                  'saved' if (x,z) in saved else 'new')
            assert flag==(kind=='new'),(x,z,kind)
            stats[kind]+=1
    assert stats['new']==1557868 and sum(stats.values())==1562500
    print('PASS eligibility',stats,hashlib.sha256(targets).hexdigest())
if __name__=='__main__':
    verify(Path(sys.argv[1]),Path(sys.argv[2]))
