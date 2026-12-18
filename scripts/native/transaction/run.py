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
(lab/"oceancanvas-donors").mkdir(exist_ok=True)
shutil.copy2(Path(sys.argv[5]),lab/"oceancanvas-donors/source.zip")
shutil.copy2(base/'eula.txt',lab)
(lab/'server.properties').write_text(f'level-name=world\nlevel-seed=4182026\nserver-ip=127.0.0.1\nserver-port={port}\nonline-mode=false\ngamemode=creative\nview-distance=3\nsimulation-distance=2\npause-when-empty-seconds=-1\n')
(client/'options.txt').write_text('tutorialStep:none\nonboardAccessibility:false\nguiScale:2\nrenderDistance:7\nmaxFps:30\nmusic:0.0\n')
init=lab/'server.gradle'
init.write_text((base/('harness.gradle' if (base/'harness.gradle').exists() else 'server.gradle')).read_text().replace(base.as_posix(),lab.as_posix()).replace('5G','2G'))
mode=sys.argv[6]
if mode=="crash":
    with socket.socket() as sock:
        sock.bind(("127.0.0.1",0));debugport=sock.getsockname()[1]
    init.write_text(init.read_text().replace('jvmArgs ',f'jvmArgs "-agentlib:jdwp=transport=dt_socket,server=y,suspend=n,address=127.0.0.1:{debugport}",'))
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
            for _ in range(240):
                found=re.search(pattern,log("server.log"))
                if found:return found
                time.sleep(.25)
            raise AssertionError(pattern)
        def task(text):send("oceancanvas manager workflow "+text)
        send("gamerule minecraft:spawn_mobs false")
        send("gamerule minecraft:random_tick_speed 0")
        send("forceload add 16 16 95 95")
        time.sleep(3)
        send("kill @e[type=!minecraft:player]")
        send("tick freeze")
        if mode=="restart":
            expect("OC rolled back interrupted recovery")
            send("execute if block 52 52 52 minecraft:water run say REVERTED")
            expect("REVERTED")
        if mode=="crash":
            debug=open(lab/"debug.log","w")
            debugger=subprocess.Popen(["java","--add-modules","jdk.jdi",str(Path(__file__).with_name("Interrupt.java").resolve()),str(debugport)],stdout=debug,stderr=subprocess.STDOUT)
            for _ in range(100):
                if "READY" in log("debug.log"):break
                time.sleep(.2)
            else:raise AssertionError(log("debug.log"))
        task("recover source 1 1 5 5")
        token=expect(r"Replace 25 full terrain chunks and biomes, [0-9]+ block edits. Confirm ([a-f0-9]+)")[1]
        task("recover source 1 1 5 5 "+token)
        if mode=="crash":
            assert debugger.wait(timeout=90)==0 and "INTERRUPTED" in log("debug.log")
            server.wait(timeout=90)
            assert list((lab/"world/oceancanvas-native/maintenance").glob("txn-*/armed"))
        else:
            expect("Terrain transfer saved 25")
            send("execute unless block 52 52 52 minecraft:water run say COMMITTED")
            expect("COMMITTED")
            time.sleep(2)
    finally:
        if server.poll() is None:send('stop')
        server.wait(timeout=120)
assert mode=="crash" or server.returncode==0
print('PASS' ,hashlib.sha256(jar.read_bytes()).hexdigest())
