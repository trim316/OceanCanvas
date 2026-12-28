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
bundle=len(sys.argv)>4 and sys.argv[4]=="bundle"
merge=len(sys.argv)>4 and sys.argv[4]=="merge"
if sys.argv[4:]==["repair"]:(client/"repair-test").touch()
timeline="timeline" in sys.argv[4:]
stored=sys.argv[4:] in (["stored"],["deep"],["area"])
if sys.argv[4:]==["area"]:(client/"area-test").touch()
if sys.argv[4:]==["deep"]:(client/"deep-test").touch()
if stored:(client/"stored-test").touch()
if timeline:(client/"timeline-test").touch()
if bundle:(client/"bundle-test").touch()
if merge and (base/"world/oceancanvas-native/canvas_ruby/rate-v1").exists():
    shutil.copyfile(base/"world/oceancanvas-native/canvas_ruby/rate-v1",client/"expected-rate")
if merge:shutil.copyfile(Path(sys.argv[5]),client/"target.oceanproject")
plans=sys.argv[4:]==["plans"] or bundle
if plans:(client/"plans-test").touch()
savedAtlas=sys.argv[4:]==["savedatlas"]
if savedAtlas:(client/"saved-atlas-test").touch()
atlas=sys.argv[4:]==["atlas"]
if atlas:(client/"atlas-test").touch()
shutil.copytree(base/'world',lab/'world')
overnight=sys.argv[4:]==["overnight"]
if overnight:(client/"overnight-test").touch()
guards=sys.argv[4:]==["guards"]
if guards:
    import nbtlib as n
    (client/"guards-test").touch()
    classic=lab/"world/data/oceancanvas"
    classic.mkdir(exist_ok=True,parents=True)
    box=n.Compound(minX=n.Int(-8),maxX=n.Int(8),minZ=n.Int(-15),maxZ=n.Int(-1),minY=n.Int(32),maxY=n.Int(64))
    data=n.Compound(protectedRegions=n.List[n.Compound]([box]))
    n.File({"data":data},gzipped=True).save(classic/"protected_regions.dat")
if timeline and bundle:
    import json,uuid
    record=dict(id=1,kind="JOURNAL",title="Harbor",note="future dock",x=5,y=64,z=6,parent=0,needs=0,stage="RESERVED",extraNeeds=[],dimension="oceancanvas:canvas_ruby")
    frame=dict(event="Harbor",time=100,items=[record],active=0,grid="E",zones="",dimension="oceancanvas:canvas_ruby")
    book=dict(schema=1,next=2,sequence=1,history=[frame,dict(frame,event="Start",time=0,items=[])])
    native=lab/"world/oceancanvas-native"
    assert not (native/"projects-v1.json").exists()
    (native/"projects-v1.json").write_text(json.dumps(book))
    world=str(uuid.UUID(bytes=(native/"creation.saved").read_bytes()[4:20]))
    photos=client/"oceancanvas/journal"/world/"canvas_ruby/screenshots"
    photos.mkdir(parents=True)
    shutil.copy2(client/"oceancanvas/imports/chart.png",photos/("entry-1-"+str(uuid.uuid4())+".png"))
shutil.copy2(base/'eula.txt',lab)
(lab/'server.properties').write_text(f'level-name=world\nlevel-seed=4182026\nwhite-list=false\nserver-ip=127.0.0.1\nserver-port={port}\nonline-mode=false\ngamemode=creative\nview-distance=3\nsimulation-distance=2\npause-when-empty-seconds=-1\n')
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
        p=subprocess.Popen(cmd+['-Doc.lab='+client.as_posix(),'-Doc.port='+str(port),'-I',str(Path(__file__).with_name('probe.gradle').resolve()),'mapClient'],cwd=runtime,stdout=clientout,stderr=subprocess.STDOUT)
        promote=tp=False
        for _ in range(240):
            if p.poll() is not None:break
            if not tp and 'MapProbe joined' in log('server.log'):
                send('op MapProbe')
                send('time set noon')
                send('weather clear')
                send('gamemode spectator MapProbe')
                send('forceload add -64 -64 64 64')
                send(('execute in oceancanvas:canvas_ruby run ' if atlas or plans or merge else '')+'tp MapProbe 0 181 0 180 90')
                tp=True
            time.sleep(1)
        assert p.wait(timeout=60)==0 and ('OVERNIGHT UI PASS' if overnight else 'GUARDS UI PASS' if guards else 'SAVED ATLAS UI PASS' if savedAtlas else 'STORED UI PASS' if stored else 'REPAIR PASS' if sys.argv[4:]==['repair'] else 'BUNDLE PASS' if bundle or merge else 'PLANES PASS' if plans else 'ATLAS UI PASS' if atlas else 'MULTI UI PASS') in log('client.log')
        if atlas:
            import json
            svg=next((client/"oceancanvas/atlas").glob("*/atlas.svg"))
            assert svg.read_text().count("<circle ")==2
            assert "oceancanvas:canvas_ruby" in svg.with_name("index.html").read_text()
            frame=json.loads(svg.with_name("projects.json").read_text())
            assert frame["dimension"]=="oceancanvas:canvas_ruby" and len(frame["items"])==6
            print("RUBY EXPORT PASS")
    finally:
        if server.poll() is None:send('stop')
        server.wait(timeout=120)
assert server.returncode==0
if guards:
    assert (lab/"world/oceancanvas-native/protected.chunks").is_file() and not (lab/"world/oceancanvas-native/protected.regions").exists()
print("PASS",hashlib.sha256((lab/"mods"/jar.name).read_bytes()).hexdigest())

if bundle:
    from zipfile import ZipFile
    import json
    with ZipFile(next((client/"oceancanvas/packages").glob("*.oceanproject"))) as z:
        pack=json.loads(z.read("project.json"))
        assert pack["format"]==("OceanCanvas/3" if timeline else "OceanCanvas/2") and len(pack["sheets"])==2 and len(z.namelist())==(3 if timeline else 2)
if merge:
    import nbtlib
    for name in ("ruby","cove"):
        data=nbtlib.load(lab/f"world/dimensions/oceancanvas/canvas_{name}/data/oceancanvas/planning_data.dat")["data"]
        assert data["objects"][0]["name"]=="oceancanvas:canvas_"+name
        assert len(data.get("referenceLayers",[]))==int(name=="ruby")
    root=lab/"world/oceancanvas-native"
    assert "EXPAND" in (root/"canvas_ruby/state-v1").read_text()
    cove=Path("oceancanvas-native/canvas_cove/state-v1")
    assert (lab/"world"/cove).exists()==(base/"world"/cove).exists()
    if (base/"world"/cove).exists():assert (lab/"world"/cove).read_bytes()==(base/"world"/cove).read_bytes()
    assert not list(root.glob("expand-*.txt"))
    if timeline:
        import json
        history=json.loads((root/"projects-v1.json").read_text())["history"]
        assert [f["event"] for f in history]==["Harbor","Start"]
        photo,=(client/"oceancanvas/journal").glob("*/canvas_ruby/screenshots/entry-1-*.png")
        assert photo.read_bytes()==(client/"oceancanvas/imports/chart.png").read_bytes()
        print("TIMELINE AND MEDIA PASS")
    print("BUNDLE SAVE AND ISOLATION PASS")
