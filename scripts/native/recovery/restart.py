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
folder=lab/"world/dimensions/minecraft/overworld/data/oceancanvas"
folder.mkdir(parents=True,exist_ok=True)
def row(**kw):return Compound({k:(Int(v) if isinstance(v,int) else String(v)) for k,v in kw.items()})
def rows(*items):return List[Compound](items)
def fixture(name,**fields):
    File({"data":Compound(fields),"DataVersion":Int(5000)},gzipped=True).save(folder/(name+".dat"))
fixture("workspace_data",schema=Int(3),projects=rows(row(id="port",name="Port")),activeWorkProject=String("port"),
        tasks=rows(row(id="pier",title="Pier",projectId="port",x=16,z=-20)),
        journal=rows(Compound(id=String("log"),epochMillis=Long(100),text=String("Dredged"))),
        atlasFeatures=rows(row(id="reef",name="Reef",type="NATURE",x=4,z=-8)))
fixture("atlas_routes",routes=rows(Compound(name=String("Bay"),stops=rows(row(title="Jetty",x=8,z=11)))))
fixture("plan_library",schema=Int(1),bookmarks=rows(row(id="inlet",name="Inlet",centerX=-18,centerZ=34)))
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
        send("data get block -93 44 22 Items")
        expect("minecraft:diamond")
        task("catalog -6 0 0")
        expect("Catalog 1 starts")
        task("workspace")
        token=expect(r"Workspace import 6 items. Confirm ([0-9a-f]+)")[1]
        task("workspace invalid")
        expect("Stale workspace")
        task("workspace "+token)
        expect("Imported workspace 6")
        task("workspace")
        expect("Workspace already imported")
    finally:
        if server.poll() is None:send('stop')
        server.wait(timeout=120)
assert server.returncode==0
print('PASS' ,hashlib.sha256(jar.read_bytes()).hexdigest())
import json,zipfile
native=lab/"world/oceancanvas-native"
frame=json.loads((native/"projects-v1.json").read_text())["history"][0]
items=frame["items"]
assert items[0]["id"]==frame["active"]==items[1]["parent"]
assert [i["title"] for i in items]==["Port","Pier","Journal 100","Reef","Bay / Jetty","Inlet"]
assert items[-1]["x"]==-18 and items[-1]["z"]==34
with zipfile.ZipFile(next((native/"maintenance").glob("workspace-*.zip"))) as archive:
    assert archive.testzip() is None
    for name in ("workspace_data","atlas_routes","plan_library"):
        assert archive.read(name+".dat")== (folder/(name+".dat")).read_bytes()
print("WORKSPACE PASS")
