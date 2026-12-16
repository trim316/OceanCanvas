"""Test in disposable copies of a completed 500 stage. Requires cached Loom 26.2 assets."""
from pathlib import Path
import subprocess,sys,shutil,time,hashlib,socket
lab,base,jar=map(lambda s:Path(s).resolve(),sys.argv[1:4])
runtime=Path(__file__).resolve().parents[3]/'runtime-src'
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
fresh=len(sys.argv)>4
if fresh:
    shutil.copy2(sys.argv[4],client/'transfer.oceanproject')
    if len(sys.argv)>5:shutil.copytree(Path(sys.argv[5]),lab/'world')
else:
    shutil.copytree(base/'world',lab/'world')
shutil.copy2(base/'eula.txt',lab)
native=lab/'world/oceancanvas-native'
if not fresh and not (native/'expand-1.txt').exists():
    (native/'protected.regions').write_text('0 0\n')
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
        if fresh or (native/'expand-1.txt').exists():
            for _ in range(180):
                current=log('server.log')
                assert 'OC halted' not in current and server.poll() is None
                if 'OC finished COMPLETE' in current or 'OC native COMPLETE' in current:break
                time.sleep(1)
            else:raise TimeoutError("generation")
        p=subprocess.Popen(cmd+['-Doc.lab='+client.as_posix(),'-Doc.port='+str(port),'-I',str(Path(__file__).with_name('probe.gradle').resolve()),'mapClient'],cwd=runtime,stdout=clientout,stderr=subprocess.STDOUT)
        promote=tp=False
        for _ in range(240):
            if p.poll() is not None:break
            if not tp and 'MapProbe joined' in log('server.log'):
                send('time set noon')
                send('weather clear')
                send('gamemode spectator MapProbe')
                send('forceload add -64 -64 64 64')
                send('tp MapProbe 0 181 0 180 90')
                tp=True
            if not promote and 'GROW step=3 op=false' in log('client.log'):
                assert fresh or (lab/'world/oceancanvas-native/protected.regions').read_text().strip()=='0 0'
                send('op MapProbe')
                promote=True
            time.sleep(1)
        assert p.wait(timeout=60)==0 and 'GROW PASS' in log('client.log')
    finally:
        if server.poll() is None:send('stop')
        server.wait(timeout=120)
assert server.returncode==0
print("PASS",hashlib.sha256(jar.read_bytes()).hexdigest())
