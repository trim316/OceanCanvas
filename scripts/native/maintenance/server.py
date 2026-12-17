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
legacy=lab/'world/dimensions/minecraft/overworld/data/oceancanvas/planning_data.dat'
plan=nbtlib.load(legacy)
plan['data']['schema']=nbtlib.Int(1)
obj=plan['data']['objects'][0]
obj['id']=nbtlib.String('old_1234')
obj.pop('widthBlocks',None)
plan.save()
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
        task("add daily 0 60 save")
        task("add later 10 0 save")
        task("migrate")
        token=expect(r"Migrate 1 paths and 0 references. Confirm ([0-9a-f-]+)")[1]
        task("migrate "+token)
        expect("Plan migrated 1")
        send("forceload add 48 48")
        time.sleep(2)
        send("setblock 52 80 52 minecraft:stone")
        time.sleep(.5)
        task("live 52 80 52 52 80 52")
        token=expect(r"Replace 1 blocks including edits. Confirm ([0-9a-f-]+)")[1]
        task("live 52 80 52 52 80 52 stale")
        expect("Stale preview")
        task("live 52 80 52 52 80 52 "+token)
        expect("Live canvas applied 1")
        send("execute if block 52 80 52 minecraft:air run say LIVE_PASS")
        expect("LIVE_PASS")
        task("add once 0 0 health")
        for _ in range(120):
            if (lab/"world/oceancanvas-native/maintenance/once.log").exists():break
            time.sleep(.5)
        else:raise TimeoutError("scheduled scan")
    finally:
        if server.poll() is None:send('stop')
        server.wait(timeout=120)
assert server.returncode==0
assert (lab/"world/oceancanvas-native/maintenance/daily.log").exists()
assert str(nbtlib.load(legacy)['data']['objects'][0]['id']).startswith("v_")
print('PASS' ,hashlib.sha256(jar.read_bytes()).hexdigest())
