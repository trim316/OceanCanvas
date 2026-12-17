"""Test in disposable copies of a completed 500 stage. Requires cached Loom 26.2 assets."""
from pathlib import Path
import subprocess,sys,shutil,time,hashlib,socket
lab,base,jar=map(lambda s:Path(s).resolve(),sys.argv[1:4])
runtime=Path('runtime-src').resolve()
lab.mkdir()
client=lab/'client'
with socket.socket() as sock:
    sock.bind(('127.0.0.1',0))
    port=sock.getsockname()[1]
for folder in (lab,client):
    (folder/'mods').mkdir(parents=True)
    for item in (jar,next((base/'mods').glob('fabric-api*.jar'))):
        shutil.copy2(item,folder/'mods')
(client/'oceancanvas/imports').mkdir(parents=True)
shutil.copyfile(runtime.parent/'production-src/src/main/resources/assets/oceancanvas/icon.png',client/'oceancanvas/imports/chart.png')
import re,nbtlib
shutil.copytree(Path(sys.argv[4]),lab/'world')
(lab/"oceancanvas-donors").mkdir()
import io,zlib,struct
from nbtlib import Compound,Int,String,List,Byte
source=lab/'source'
shutil.copytree(Path(sys.argv[4]),source)
def edit(world,z,donor):
    file=world/'dimensions/minecraft/overworld/region/r.-1.0.mca'
    with file.open('r+b') as f:
        f.seek(4*(26+32*z))
        loc=int.from_bytes(f.read(4),'big')
        offset=(loc>>8)*4096
        f.seek(offset)
        size,kind=struct.unpack('>IB',f.read(5))
        assert kind==2
        n=nbtlib.File.parse(io.BytesIO(zlib.decompress(f.read(size-1))))
        if donor:
            if z:
                chest=n['block_entities'][0]
                del chest['LootTable'],chest['LootTableSeed']
                chest['Items']=List[Compound]([Compound(Slot=Byte(0),id=String("minecraft:diamond"),count=Int(7))])
                for key,typ,y in [('block_ticks','minecraft:sand',40),('fluid_ticks','minecraft:water',56)]:
                    n[key]=List[Compound]([Compound(x=Int(-92),y=Int(y),z=Int(19),p=Int(1),t=Int(30000),i=String(typ))])
        else:
            n['structures']['starts']=Compound()
            n['structures']['References']=Compound()
        raw=io.BytesIO();n.write(raw)
        packed=zlib.compress(raw.getvalue(),9)
        assert len(packed)+5<=(loc&255)*4096
        f.seek(offset);f.write(struct.pack('>IB',len(packed)+1,2)+packed)
for z in (0,1):
    edit(source,z,True);edit(lab/'world',z,False)
subprocess.run(["java","-cp",jar,"net.oceancanvas.v2.WorldArchive","backup",source,lab/"oceancanvas-donors/source.zip"],check=True)
shutil.copy2(base/'eula.txt',lab)
(lab/'server.properties').write_text(f'level-name=world\nlevel-seed=4182026\nserver-ip=127.0.0.1\nserver-port={port}\nonline-mode=false\ngamemode=creative\nview-distance=3\nsimulation-distance=2\npause-when-empty-seconds=-1\n')
(client/'options.txt').write_text('tutorialStep:none\nonboardAccessibility:false\nguiScale:2\nrenderDistance:7\nmaxFps:30\nmusic:0.0\n')
init=lab/'server.gradle'
init.write_text((base/('harness.gradle' if (base/'harness.gradle').exists() else 'server.gradle')).read_text().replace(base.as_posix(),lab.as_posix()).replace('5G','2G'))
cmd=[str(runtime/'gradlew.bat'),'--offline']
def log(name):
    return (lab/name).read_text(errors='replace')
def send(message):
    server.stdin.write(message+'\n');server.stdin.flush()
with (lab/'server.log').open('w') as out,(lab/'client.log').open('w') as clientout:
    server=subprocess.Popen(cmd+['-I',str(init),'acceptWorld'],cwd=runtime,stdin=subprocess.PIPE,text=True,stdout=out,stderr=subprocess.STDOUT)
    try:
        for _ in range(120):
            if 'Done (' in log('server.log'):break
            assert server.poll() is None
            time.sleep(1)
        else:raise TimeoutError('server')

        def expect(pattern):
            for _ in range(60):
                found=re.search(pattern,log("server.log"))
                if found:return found
                time.sleep(.25)
            raise AssertionError(pattern)
        def task(text):send("oceancanvas manager workflow "+text)
        send("gamerule minecraft:spawn_mobs false")
        send("gamerule minecraft:random_tick_speed 0")
        send("forceload add -96 0 -81 31")
        time.sleep(2)
        send("kill @e[type=!minecraft:player]")
        send("setblock -93 44 22 minecraft:water")
        time.sleep(1)
        task("recover source -6 0 -6 0")
        expect("Include every structure")
        task("recover source -6 0 -6 1")
        token=expect(r"Confirm ([0-9a-f]+)")[1]
        send("setblock -91 85 20 minecraft:stone")
        task("recover source -6 0 -6 1 "+token)
        expect("Stale transfer")
        send("setblock -91 85 20 minecraft:air")
        task("recover source -6 0 -6 1 "+token)
        expect("Terrain transfer saved 2")
        send("data get block -93 44 22 Items")
        expect("minecraft:diamond")
        time.sleep(2)
    finally:
        if server.poll() is None:send('stop')
        server.wait(timeout=120)
assert server.returncode==0
print('PASS' ,hashlib.sha256(jar.read_bytes()).hexdigest())
