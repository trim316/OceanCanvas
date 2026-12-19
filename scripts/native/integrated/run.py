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
from nbtlib import File,Compound,Int,List,String
data=lab/"world/dimensions/minecraft/overworld/data/oceancanvas"
data.mkdir(exist_ok=True,parents=True)
restart=len(sys.argv)>5
legacy='.66.0.jar' in jar.name
if not restart:
    (lab/"world/datapacks").mkdir(exist_ok=True)
    shutil.copy2("release/v1.13/OceanCanvas-Studio-26.2.zip",lab/"world/datapacks")
    tasks=List[Compound]([Compound(id=String(name),title=String(name)) for name in ("launch","dock","rail")])
    tasks[0]["dependencies"]=List[String]([String("dock"),String("rail")])
    f=data/"workspace_data.dat"
    assert not f.exists()
    File({"data":Compound(schema=Int(3),tasks=tasks),"DataVersion":Int(5000)},gzipped=True).save(f)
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
            for _ in range(180):
                found=re.search(pattern,log("server.log"))
                if found:return found
                time.sleep(.25)
            raise AssertionError(pattern)
        def task(text):send("oceancanvas manager workflow "+text)
        if not restart:
            task("workspace")
            token=expect("Workspace import 3 items. Confirm ([a-f0-9]+)")[1]
            task("workspace "+token)
            expect("Imported workspace 3")
        if restart and sys.argv[5]=="links":
            task("workspace links")
            token=expect("Restore 1 workspace links. Confirm ([a-f0-9]+)")[1]
            task("workspace links "+token)
            expect("Restored workspace links 1")
            task("workspace links")
            expect("No missing workspace links")
        def studio(line):send("execute in oceancanvas:studio run "+line)
        if not legacy:
            studio("forceload add 0 0")
            studio("forceload add 608 608")
            send("forceload add 608 608")
            send("forceload add 0 0")
            time.sleep(5)
            studio("execute if block 5 52 5 minecraft:water run say STUDIO_WATER")
            expect("STUDIO_WATER")
            studio("execute if biome 5 52 5 minecraft:ocean run say STUDIO_BIOME")
            expect("STUDIO_BIOME")
            if not restart or sys.argv[5]=="links":studio("setblock 5 105 5 minecraft:diamond_block")
            studio("execute if block 5 105 5 minecraft:diamond_block run say STUDIO_BUILD")
            send("execute in minecraft:overworld unless block 5 105 5 minecraft:diamond_block run say ISOLATED")
            expect("STUDIO_BUILD")
            expect("ISOLATED")
            for dim in ("minecraft:overworld","oceancanvas:studio"):
                send("execute in "+dim+" if loaded 608 64 608 run say EXTERIOR_"+dim)
                expect("EXTERIOR_"+dim)
        send("save-all flush")
        expect("Saved the game")
    finally:
        if server.poll() is None:send('stop')
        server.wait(timeout=120)
assert server.returncode==0
import json
book=json.loads((lab/"world/oceancanvas-native/projects-v1.json").read_text())
items={i["title"]:i for i in book["history"][0]["items"]}
assert items["launch"]["needs"]==items["dock"]["id"]
if legacy:assert "extraNeeds" not in items["launch"]
else:assert items["launch"]["extraNeeds"]==[items["rail"]["id"]]
print("DEPENDENCIES AND STUDIO PASS",restart,hashlib.sha256(jar.read_bytes()).hexdigest())
