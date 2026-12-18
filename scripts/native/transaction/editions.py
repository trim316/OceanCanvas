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
for key in "atlas_routes boundary_canary forever_world_data forever_world_stewardship metadata_snapshots p1w3_evidence p1w4_stewardship p4_planning_data p5_pipeline_data pipeline_snapshots plan_library planning_data program_p6_p9 project_data terrain_state workspace_data".split():
    path=data/(key+".dat")
    if path.exists():continue
    fields=Compound(schema=Int(1))
    if key=="forever_world_data":
        fields["protectedBuilds"]=List[String]([String("-1\tcG9ydA\tT2xkIERvY2s\t99")])
    File({"data":fields,"DataVersion":Int(5000)},gzipped=True).save(path)
original={p:p.read_bytes() for p in data.glob('*.dat')}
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
            for _ in range(70):
                found=re.search(pattern,log("server.log"))
                if found:return found
                time.sleep(.25)
            raise AssertionError(pattern)
        def task(text):send("oceancanvas manager workflow "+text)
        task("records")
        token=expect(r"Convert 16 stores, [0-9]+ records, add 1 locks. Confirm ([a-f0-9]+)")[1]
        task("records "+token)
        expect("Converted 16 stores")
        task("records find Old")
        expect("Old Dock")
        task("records find Jetty")
        expect("Jetty")
        edit="records edit 1 /stops/0/title Pier"
        task(edit)
        token=expect("Create records edition 1. Confirm ([a-f0-9]+)")[1]
        task(edit+" "+token)
        expect("Saved records edition 1")
        task(edit+" "+token)
        expect("Stale records edition")
        task("records find Pier")
        expect("Pier")
        task("records restore 0")
        token=expect("Create records edition 2. Confirm ([a-f0-9]+)")[1]
        task("records restore 0 "+token)
        expect("Saved records edition 2")
        task("records history")
        expect("Current edition 2")
    finally:
        if server.poll() is None:send('stop')
        server.wait(timeout=120)
assert server.returncode==0
import json
native=lab/"world/oceancanvas-native"
assert "-1 -1" in (native/"protected.regions").read_text()
records=[json.loads(s) for s in (native/"maintenance/records-v1.jsonl").read_text().splitlines()]
assert len(records)==int(re.search(r"Convert 16 stores, (\d+)",log("server.log"))[1]) and records[0]["collection"]=="routes"
assert len(set(r["store"] for r in records))==16
assert any(r["collection"]=="protectedBuilds" and r["data"]["label"]=="Old Dock" for r in records)
folder=next((native/"maintenance").glob("editions-*"))
assert json.loads((folder/"1.jsonl").read_text().splitlines()[0])["data"]["stops"][0]["title"]=="Pier"
assert (folder/"2.jsonl").read_bytes()==(native/"maintenance/records-v1.jsonl").read_bytes()
print("INDEX PASS",len(records))
assert all(p.read_bytes()==b for p,b in original.items()),[p.name for p,b in original.items() if p.read_bytes()!=b]
print('PASS' ,hashlib.sha256(jar.read_bytes()).hexdigest())
