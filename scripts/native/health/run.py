"""Test in disposable copies of a completed 4000 stage with same-seed monument. Requires cached Loom 26.2 assets."""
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
archive=Path(sys.argv[4]).resolve()
shutil.copy2(archive,lab/'oceancanvas-repair.zip')
subprocess.run(['java','-cp',str(jar),'net.oceancanvas.v2.WorldArchive','restore',str(archive),str(lab/'world')],check=True)
(lab/'oc12-fixture').touch()
shutil.copy2(base/'eula.txt',lab)
(lab/'server.properties').write_text(f'level-name=world\nlevel-seed=4182026\nserver-ip=127.0.0.1\nserver-port={port}\nonline-mode=false\ngamemode=creative\nview-distance=3\nsimulation-distance=2\npause-when-empty-seconds=-1\n')
(client/'options.txt').write_text('tutorialStep:none\nonboardAccessibility:false\nguiScale:2\nrenderDistance:3\nmaxFps:30\nmusic:0.0\n')
init=lab/'server.gradle'
init.write_text((base/('harness.gradle' if (base/'harness.gradle').exists() else 'server.gradle')).read_text().replace(base.as_posix(),lab.as_posix()).replace('5G','2G'))
cmd=[str(runtime/'gradlew.bat'),'--offline']
def log(name):
    return (lab/name).read_text(errors='replace')
def send(message):
    server.stdin.write(message+'\n');server.stdin.flush()
with (lab/'server.log').open('w') as out,(lab/'client.log').open('w') as clientout:
    servercmd=cmd+['-Doc.lab='+lab.as_posix(),'-I',str(init),'-I',str(Path(__file__).with_name('server').resolve()/'probe.gradle'),'acceptWorld']
    server=subprocess.Popen(servercmd+['-Doc.phase=inject'],cwd=runtime,stdin=subprocess.PIPE,text=True,stdout=out,stderr=subprocess.STDOUT)
    try:
        for _ in range(120):
            if 'Done (' in log('server.log'):break
            assert server.poll() is None
            time.sleep(1)
        else:raise TimeoutError('server')
        p=subprocess.Popen(cmd+['-Doc.lab='+client.as_posix(),'-Doc.port='+str(port),'-I',str(Path(__file__).with_name('client').resolve()/'probe.gradle'),'mapClient'],cwd=runtime,stdout=clientout,stderr=subprocess.STDOUT)
        promoted=restored=changed=False
        for _ in range(720):
            if p.poll() is not None:break
            text=log('client.log')
            if not promoted and 'HEALTH step=3 op=false' in text:
                send('tp MapProbe 0 75 0')
                send('op MapProbe')
                promoted=True
            if not restored and 'HEALTH step=10' in text:
                send('setblock 0 40 0 minecraft:sand')
                restored=True
            if not changed and 'HEALTH step=14' in text:
                with (lab/'world/oceancanvas-native/protected.regions').open('x') as f:f.write('1 1\n')
                changed=True
            time.sleep(.25)
        assert p.wait(timeout=60)==0 and 'HEALTH client PASS' in log('client.log')
        assert 'Floor XZ 0 0' in next((lab/'oceancanvas-reports').glob('*.txt')).read_text()
    finally:
        if server.poll() is None:send('stop')
        server.wait(timeout=120)
assert server.returncode==0
with (lab/'restart.log').open('w') as out:
    subprocess.run(servercmd+['-Doc.phase=verify'],cwd=runtime,stdout=out,stderr=subprocess.STDOUT,timeout=150,check=True)
assert 'HEALTH restart PASS' in log('restart.log')
print("PASS",hashlib.sha256(jar.read_bytes()).hexdigest())
