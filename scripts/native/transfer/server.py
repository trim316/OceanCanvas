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
from nbtlib import File,Compound,Int,Long,List,String
data=lab/"world/dimensions/minecraft/overworld/data/oceancanvas"
data.mkdir(parents=True,exist_ok=True)
for key,fields in [
    ("project_data",dict(regions=List[Compound]([Compound(regionName=String("Harbor"),stage=String("DETAILING"),notes=String("Breakwater"))]),milestones=List[String]([String("Docks")]),currentProject=String("Harbor"))),
    ("terrain_state",dict(chunks=List[Compound]([Compound(chunkKey=Long(-1),state=String("CUSTOM_OR_MODIFIED"))])))]:
    File({"data":Compound(schema=Int(1),**fields),"DataVersion":Int(5000)},gzipped=True).save(data/(key+".dat"))
(lab/"oceancanvas-donors").mkdir()
shutil.copyfile(sys.argv[5],lab/"oceancanvas-donors/source.zip")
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
        send("forceload add 48 48 79 79")
        time.sleep(2)
        send("kill @e[type=!minecraft:player]")
        time.sleep(.5)
        task("transfer source 3 3 4 4")
        token=expect(r"Replace 4 full terrain chunks and biomes, [0-9]+ block edits. Confirm ([0-9a-f]+)")[1]
        task("transfer source 3 3 4 4 invalid")
        expect("Stale transfer")
        task("transfer source 3 3 4 4 "+token)
        expect("Terrain transfer saved 4")
        task("stores")
        token=expect(r"Import 2 records, 1 terrain entries, add 1 region locks. Confirm ([0-9a-f]+)")[1]
        task("stores "+token)
        expect("Legacy stores migrated 2")
        time.sleep(4)
    finally:
        if server.poll() is None:send('stop')
        server.wait(timeout=120)
assert server.returncode==0
print('PASS' ,hashlib.sha256(jar.read_bytes()).hexdigest())
