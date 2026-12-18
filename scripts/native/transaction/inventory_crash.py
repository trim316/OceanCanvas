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
import nbtlib,re,io,zlib,uuid,struct
from nbtlib import Compound,Int,Byte,Double,List,String,IntArray
shutil.copytree(Path(sys.argv[4]),lab/'world')
source=lab/'source'
shutil.copytree(lab/'world',source)
(lab/'oceancanvas-donors').mkdir()
id="ea44f410-0226-3f41-a38a-012b0da75db5"
f=nbtlib.load(source/'players/data'/(id+'.dat'))
f["Inventory"]=List[Compound]([Compound(Slot=Byte(0),id=String("minecraft:diamond"),count=Int(11))])
f["EnderItems"]=List[Compound]([Compound(Slot=Byte(4),id=String("minecraft:emerald"),count=Int(8))])
f["equipment"]=Compound(head=Compound(id=String("minecraft:iron_helmet"),count=Int(1)))
f.save()
mob=Compound(id=String("minecraft:pig"),UUID=IntArray([12345,67890,13579,24680]),Pos=List[Double]([Double(55),Double(65),Double(55)]),NoAI=Byte(1),NoGravity=Byte(1),PersistenceRequired=Byte(1))
nbt=nbtlib.File(dict(Entities=List[Compound]([mob]),Position=IntArray([3,3]),DataVersion=f["DataVersion"]))
raw=io.BytesIO();nbt.write(raw);data=zlib.compress(raw.getvalue())
buf=bytearray(12288)
struct.pack_into(">I",buf,4*(32*3+3),513)
struct.pack_into(">IB",buf,8192,len(data)+1,2);buf[8197:8197+len(data)]=data
(source/"dimensions/minecraft/overworld/entities/r.0.0.mca").write_bytes(buf)
subprocess.run(["java","-cp",jar,"net.oceancanvas.v2.WorldArchive","backup",source,lab/"oceancanvas-donors/source.zip"],check=True)
shutil.copy2(base/'eula.txt',lab)
(lab/'server.properties').write_text(f'level-name=world\nlevel-seed=4182026\nserver-ip=127.0.0.1\nserver-port={port}\nonline-mode=false\ngamemode=creative\nview-distance=3\nsimulation-distance=2\npause-when-empty-seconds=-1\n')
(client/'options.txt').write_text('tutorialStep:none\nonboardAccessibility:false\nguiScale:2\nrenderDistance:7\nmaxFps:30\nmusic:0.0\n')
init=lab/'server.gradle'
init.write_text((base/('harness.gradle' if (base/'harness.gradle').exists() else 'server.gradle')).read_text().replace(base.as_posix(),lab.as_posix()).replace('5G','2G'))
mode='crash'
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
            for _ in range(480):
                found=re.search(pattern,log("server.log"))
                if found:return found
                if "Maintenance refused" in log("server.log").split("Entity already loaded")[-1] and "Entity already loaded" in log("server.log"):raise AssertionError(pattern)
                time.sleep(.25)
            raise AssertionError(pattern)
        def task(text):send("oceancanvas manager workflow "+text)
        p=subprocess.Popen(cmd+['-Doc.lab='+client.as_posix(),'-Doc.port='+str(port),'-I',str(Path(__file__).with_name('probe.gradle').resolve()),'mapClient'],cwd=runtime,stdout=clientout,stderr=subprocess.STDOUT)
        expect("MapProbe joined")
        send("give MapProbe minecraft:apple 1")
        time.sleep(1)
        task("inventory source "+id)
        token=expect(r"with 2 stacks. Confirm ([0-9a-f]+)")[1]
        if mode=="crash":
            debug=open(lab/"debug.log","w")
            debugger=subprocess.Popen(["java","--add-modules","jdk.jdi",str(Path(__file__).with_name("Interrupt.java").resolve()),str(debugport)],stdout=debug,stderr=subprocess.STDOUT)
            for _ in range(100):
                if "READY" in log("debug.log"):break
                time.sleep(.2)
            else:raise AssertionError(log("debug.log"))
        task("inventory source "+id+" "+token)
        assert debugger.wait(timeout=90)==0 and "INTERRUPTED" in log("debug.log")
        server.wait(timeout=90)
        assert list((lab/"world/oceancanvas-native/maintenance").glob("txn-*/armed"))
        assert nbtlib.load(lab/'world/players/data'/(id+'.dat'))["Inventory"][0]["id"]=="minecraft:diamond"
    finally:
        if server.poll() is None:send('stop')
        server.wait(timeout=120)
print("INTERRUPTED INVENTORY",hashlib.sha256(jar.read_bytes()).hexdigest())
