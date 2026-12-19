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
mode=sys.argv[5]
if mode in ("recover","restart","crash","entities"):
    (lab/"oceancanvas-donors").mkdir()
    shutil.copy2(sys.argv[6],lab/"oceancanvas-donors/source.zip")
shutil.copy2(base/'eula.txt',lab)
(lab/'server.properties').write_text(f'level-name=world\nlevel-seed=4182026\nserver-ip=127.0.0.1\nserver-port={port}\nonline-mode=false\ngamemode=creative\nview-distance=3\nsimulation-distance=2\npause-when-empty-seconds=-1\n')
(client/'options.txt').write_text('tutorialStep:none\nonboardAccessibility:false\nguiScale:2\nrenderDistance:7\nmaxFps:30\nmusic:0.0\n')
init=lab/'server.gradle'
init.write_text((base/('harness.gradle' if (base/'harness.gradle').exists() else 'server.gradle')).read_text().replace(base.as_posix(),lab.as_posix()).replace('5G','2G'))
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
            for _ in range(180):
                found=re.search(pattern,log("server.log"))
                if found:return found
                time.sleep(.25)
            raise AssertionError(pattern)
        def task(text):send("oceancanvas manager workflow studio "+text)
        def confirm(text):
            offset=len(log("server.log"))
            task(text)
            for _ in range(100):
                info=log("server.log")[offset:]
                found=re.search("Confirm ([a-f0-9]+)",info)
                if found:
                    task(text+" "+found[1]);return
                if "Maintenance refused" in info:raise AssertionError(info[-300:])
                time.sleep(.25)
            raise TimeoutError(text)
        def studio(line):send("execute in oceancanvas:studio run "+line)
        def complete():
            for _ in range(240):
                if "Studio COMPLETE" in log("server.log"):return
                if "Studio stopped" in log("server.log"):raise RuntimeError("stalled")
                time.sleep(1)
            raise TimeoutError("pregen")
        task("status")
        if mode=="atlas":
            send("forceload add 0 0")
            time.sleep(3)
            command="oceancanvas manager workflow atlas 0 0 1"
            send(command)
            token=expect("Atlas entries in [0-9]+ loaded chunks. Confirm ([a-f0-9-]+)")[1]
            send(command+" "+token)
            expect("Catalog saved")
            send(command)
            expect("No new Atlas entries")
        if mode in ("donor","entities"):
            send("gamerule minecraft:spawn_mobs false")
            studio("forceload add 48 48")
            time.sleep(3)
            studio("kill @e[type=!minecraft:player]")
            time.sleep(2)
            if mode=="donor":
                studio('summon minecraft:pig 52 80 52 {NoAI:1b,NoGravity:1b,PersistenceRequired:1b,Tags:["studio_fixture"]}')
            else:
                confirm("entities source 3 3 3 3")
                expect("Entities saved 1")
                task("entities source 3 3 3 3")
                expect("Entity already loaded")
                send("execute in minecraft:overworld unless entity @e[tag=studio_fixture,distance=0..] run say NO_OVERWORLD_PIG")
                expect("NO_OVERWORLD_PIG")
            studio("execute if entity @e[tag=studio_fixture,distance=0..] run say STUDIO_PIG")
            expect("STUDIO_PIG")
        if mode=="refresh":
            expect("Studio COMPLETE")
            confirm("pregen")
            expect("Studio RUNNING")
            expect("Studio COMPLETE 3136/3136 queued=0 bounds=-250 -250 640 640 retained=1046 locks=1.*")
            for _ in range(120):
                if log("server.log").count("Studio COMPLETE")>=2:break
                if "Studio stopped" in log("server.log"):raise RuntimeError("stalled")
                time.sleep(1)
            else:raise TimeoutError()
        if mode=="start":
            expect("Studio IDLE")
            confirm("protect -1 -1")
            expect("locks=1")
            confirm("pregen")
            expect("Studio RUNNING")
            task("pause")
            expect("Studio PAUSED")
        if mode=="resume":
            expect("Studio PAUSED")
            task("resume")
            complete()
            confirm("expand 0 0 390 390")
            expect("Studio expansion scheduled")
        if mode in ("expand","recover","crash","restart"):
            complete()
            task("status")
            expect("bounds=-250 -250 640 640")
            studio("forceload add 560 48")
            time.sleep(3)
            studio("execute if block 561 52 49 minecraft:water run say EXPANDED_WATER")
            expect("EXPANDED_WATER")
        if mode in ("recover","restart","crash"):
            send("gamerule minecraft:spawn_mobs false")
            studio("forceload add 48 48")
            send("forceload add 48 48")
            time.sleep(4)
            studio("kill @e[type=!minecraft:player]")
            send("tick freeze")
            if mode!="restart":
                studio("setblock 52 80 52 minecraft:gold_block")
                send("setblock 52 80 52 minecraft:iron_block")
                send("save-all flush")
                expect("Saved the game")
                confirm("protect 0 0")
                expect("locks=2")
                task("recover source 3 3 3 3")
                expect("Unloaded, protected, occupied or structure chunk")
                confirm("unlock 0 0")
            else:expect("rolled back interrupted recovery 3 files")
            studio("execute if block 52 80 52 minecraft:gold_block run say PRIOR_STUDIO")
            expect("PRIOR_STUDIO")
            if mode=="crash":
                debug=open(lab/"debug.log","w")
                debugger=subprocess.Popen(["java","--add-modules","jdk.jdi",str(Path(__file__).parent.parent.joinpath("transaction/Interrupt.java").resolve()),str(debugport)],stdout=debug,stderr=subprocess.STDOUT)
                for _ in range(100):
                    if "READY" in log("debug.log"):break
                    time.sleep(.2)
                else:raise AssertionError(log("debug.log"))
            confirm("recover source 3 3 3 3")
            if mode=="crash":
                assert debugger.wait(timeout=90)==0 and "INTERRUPTED" in log("debug.log")
                server.wait(timeout=90)
                assert list((lab/"world/oceancanvas-native/maintenance").glob("txn-*/armed"))
                print("STUDIO CRASH PASS")
                sys.exit()

            expect("Studio Terrain transfer saved 1")
            studio("execute if block 52 80 52 minecraft:air run say RECOVERED_STUDIO")
            send("execute if block 52 80 52 minecraft:iron_block run say OVERWORLD_INTACT")
            expect("RECOVERED_STUDIO");expect("OVERWORLD_INTACT")
        send("save-all flush")
        expect("Saved the game")
    finally:
        if server.poll() is None:send('stop')
        server.wait(timeout=120)
assert server.returncode==0
print("STUDIO PASS",mode,hashlib.sha256(jar.read_bytes()).hexdigest())
