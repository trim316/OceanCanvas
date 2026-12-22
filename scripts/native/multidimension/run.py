"""Test in disposable copies of a completed 500 stage. Requires cached Loom assets for the target version."""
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
classic=sys.argv[5]=="classic"
mode="historical" if classic else sys.argv[5]
if mode=="rates":
    for label in ("ruby","cove"):
        shutil.copy2(Path(sys.argv[6])/("OceanCanvas-extra-"+label+".zip"),lab/"world/datapacks")
if mode=="archive":
    from nbtlib import File,Compound,Int,String,List
    originals={}
    for path,word in (("data","ClassicHarbor"),("dimensions/minecraft/overworld/data","FutureHarbor")):
        f=lab/"world"/path/"oceancanvas/unknown.dat"
        f.parent.mkdir(parents=True,exist_ok=True)
        assert not f.exists()
        File({"data":Compound(schema=Int(999),ports=List[Compound]([Compound(name=String(word))]))},gzipped=True).save(f)
        originals[f]=f.read_bytes()
if mode=="recover":
    (lab/"oceancanvas-donors").mkdir()
    shutil.copy2(sys.argv[6],lab/"oceancanvas-donors/source.zip")
if mode=="plans":
    folder=lab/"world/dimensions/oceancanvas"
    ruby=folder/"canvas_ruby/data/oceancanvas/planning_data.dat"
    cove=folder/"canvas_cove/data/oceancanvas/planning_data.dat"
    legacy=nbtlib.load(ruby)
    legacy["data"]["schema"]=nbtlib.Int(1)
    legacy["data"]["objects"][0]["id"]=nbtlib.String("road_one")
    legacy.save()
    cove_original=nbtlib.load(cove)["data"]
if mode in ("create","old","historical","before"):
    from nbtlib import File,Compound,Int,String,List,Byte
    root=lab/("world/data/oceancanvas" if classic else "world/dimensions/minecraft/overworld/data/oceancanvas")
    root.mkdir(parents=True,exist_ok=True)
    f=root/"workspace_data.dat"
    assert not f.exists()
    check=Compound(id=String("seal"),text=String("Fit seals"),complete=Byte(0))
    tasks=List[Compound]([Compound(id=String("build"),title=String("Build")),
        Compound(id=String("dock"),title=String("Dock"),parentTaskId=String("build"),
            phaseId=String("hull"),priority=Int(3),weight=Int(4),regionName=String("Bay"),
            checklist=List[Compound]([check]))])
    data=Compound(schema=Int(3),tasks=tasks)
    if mode in ("historical","before"):
        data["projects"]=List[Compound]([Compound(id=String("dockyard"),name=String("Dockyard"),
            phases=List[Compound]([Compound(id=String("hull"),name=String("Hull"),status=String("DONE"))]),
            milestoneRecords=List[Compound]([Compound(id=String("launch"),name=String("Launch"),targetDate=String("March"))]),
            blockers=List[Compound]([Compound(id=String("fix"),text=String("Missing ore"),resolved=Byte(0))]))])
        if mode=="historical":
            route=String("r1\tUG9ydA\tV2F5\ts1,FREE,,R2F0ZQ,8,9,0")
            File({"data":Compound(routes=List[String]([route])),"DataVersion":Int(5000)},gzipped=True).save(root/"atlas_routes.dat")
    File({"data":data,"DataVersion":Int(5000)},gzipped=True).save(f)
    original=f.read_bytes()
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
    extra=[]
    if mode in ("edge","fault"):
        extra=["-Dedge.lab="+lab.as_posix(),"-I",str(Path("scripts/native/edgeprobe/probe.gradle").resolve())]
    server=subprocess.Popen(cmd+['-I',str(init)]+extra+['acceptWorld'],cwd=runtime,stdin=subprocess.PIPE,text=True,stdout=out,stderr=subprocess.STDOUT)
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
        def command(text,pattern):
            offset=len(log("server.log"))
            task(text)
            for _ in range(180):
                lines=log("server.log")[offset:]
                found=re.search(pattern,lines)
                if found:return found
                if "Maintenance refused" in lines:raise AssertionError(lines[-450:])
                time.sleep(.2)
            raise AssertionError(text)
        def confirm(text,result):
            key=command(text,r"Confirm ([a-f0-9-]+)")[1]
            command(text+" "+key,result)
        red="dimension ruby "
        blue="dimension cove "
        if mode=="archive":
            confirm("records archive",r"Converted .*archive-v1.jsonl")
            for word in ("ClassicHarbor","FutureHarbor"):
                command("records archive find "+word,word)
            assert all(f.read_bytes()==data for f,data in originals.items())
        if mode=="rates":
            confirm(red+"pregen","canvas_ruby RUNNING")
            expect("canvas_ruby COMPLETE 64/64")
        if mode in ("rates","rates_restart"):
            rate=(lab/"world/oceancanvas-native/canvas_ruby/rate-v1").read_text().split()
            assert rate[:2]==["oceancanvas:canvas_ruby","64"]
            speed=max(1,64000000000//int(rate[2]))
            command(red+"expand 0 0 256 256",f"rate={speed} chunks/s estimate=")
            assert not (lab/"world/oceancanvas-native/canvas_cove/rate-v1").exists()
            print("RATE PASS",speed)
        if mode=="growth":
            expect(r"canvas_ruby COMPLETE 144/144 queued=0 bounds=-64 -64 128 128")
            command(blue+"status",r"canvas_cove COMPLETE 400/400 queued=0 bounds=-128 -128 192 192")
            assert not list((lab/"world/oceancanvas-native").glob("expand-*.txt"))
            print("RUBY EXPANSION RESTART PASS")
        if mode=="edge":
            send("execute in oceancanvas:canvas_ruby run forceload add 32 0 64 0")
            for x in (2,4):expect(r"SCULK LOCAL PASS \["+str(x)+r", 0\]")
        if mode in ("atlas","again"):
            import json
            for name,prefix in (("ruby",red),("cove",blue)):
                dest="execute in oceancanvas:canvas_"+name+" run "
                send(dest+"forceload add 32 32")
                time.sleep(2)
                if mode=="atlas":
                    send(dest+"setblock 35 105 35 minecraft:stone")
                    send(dest+"execute if block 35 105 35 minecraft:stone run say RELIEF_"+name)
                    expect("RELIEF_"+name)
                    confirm(prefix+"atlas 2 2 0","Catalog saved")
                command(prefix+"atlas 2 2 0","No new Atlas entries in 1")
            history=json.loads((lab/"world/oceancanvas-native/projects-v1.json").read_text())["history"]
            for key in ("oceancanvas:canvas_ruby","oceancanvas:canvas_cove"):
                assert any(frame.get("dimension")==key for frame in history)
                notes=[item["note"] for item in history[0]["items"] if item.get("dimension")==key]
                assert any(note.startswith("Biome ") for note in notes),notes
                assert any(note.startswith("Shoreline") for note in notes),notes
            assert history[0]["items"][1]["info"]["parentTask"]==1
            print("SCOPED HISTORY PASS")
            if mode=="again":
                confirm(red+"protect 0 0","locks=1")
                send("tick sprint 6100")
                for _ in range(180):
                    frame=json.loads((lab/"world/oceancanvas-native/projects-v1.json").read_text())["history"][0]
                    if frame.get("dimension")=="oceancanvas:canvas_ruby" and "Region change" in frame["event"] and "L" in frame["grid"]:break
                    time.sleep(1)
                else:raise AssertionError(frame["event"])
                send("tick sprint stop")
                print("REGION CHECKPOINT PASS",frame["event"],frame["grid"])
        if mode=="plans":
            import json
            confirm(red+"migrate","Plan migrated 1")
            for name,prefix in (("ruby",red),("cove",blue)):
                command(prefix+"migrate","Plan already current")
                send("execute in oceancanvas:canvas_"+name+" run forceload add -12 0")
                time.sleep(2)
                confirm(prefix+"atlas -1 0 0","Catalog saved")
                command(prefix+"atlas -1 0 0","No new Atlas entries")
            items=json.loads((lab/"world/oceancanvas-native/projects-v1.json").read_text())["history"][0]["items"]
            pins=[i for i in items if i["note"].startswith("Implemented plan ")]
            assert len(pins)==2 and all(i["dimension"]==i["title"] for i in pins)
            print("PLAN PROMOTION PASS")
        if mode=="before":
            confirm("workspace","Imported workspace 3")
        if mode in ("historical","after"):
            if mode=="historical":confirm("workspace","Imported workspace 4")
            else:confirm("workspace links","Restored workspace links 1")
            command("workspace task 1 1","Phase Hull status=DONE complete=true")
            command("workspace task 1 2","Milestone Launch targetDate=March complete=false")
            command("workspace task 1 3","Blocker Missing ore complete=false")
            confirm("workspace task 1 3 done","Checklist saved")
            command("workspace links","No missing workspace links")
            command("workspace task 1 3","Blocker Missing ore complete=true")
            if mode=="historical":
                assert "Port / Gate" in (lab/"world/oceancanvas-native/projects-v1.json").read_text()
        if mode=="old":
            confirm("workspace","Imported workspace 2")
        if mode=="links":
            confirm("workspace links","Restored workspace links 1")
            command("workspace task 2","parent=1 phase=hull .*priority=3 weight=4.0 checks=1")
            command("workspace task 2 1","Fit seals complete=false")
            command("workspace links","No missing workspace links")
        if mode=="create":
            confirm("create ruby 128","Created oceancanvas:canvas_ruby")
            confirm("create cove 256","Created oceancanvas:canvas_cove")
            command("create ruby 128","Canvas already exists")
            command("create ../escape 90","Maintenance refused")
            confirm("workspace","Imported workspace 2")
            command("workspace task 2","parent=1 phase=hull .*priority=3 weight=4.0 checks=1")
            command("workspace task 2 1","Fit seals complete=false")
            confirm("workspace task 2 1 done","Checklist saved")
        if mode=="generate":
            command("workspace task 2 1","Fit seals complete=true")
            confirm(red+"zone -1 -1 Bay/Dock","zone=Bay/Dock")
            confirm(red+"policy Bay both","Policy saved")
            command(red+"explain -1 -1","locked=true protectedBy=Bay quietBy=Bay")
            key=command(red+"unlock -1 -1",r"Confirm ([a-f0-9-]+)")[1]
            command(red+"unlock -1 -1 "+key,"inherited protection")
            command(blue+"explain -1 -1","locked=false")
            confirm(red+"pregen","canvas_ruby RUNNING")
            confirm(blue+"pregen","canvas_cove RUNNING")
            expect("canvas_ruby COMPLETE 64/64")
            expect("canvas_cove COMPLETE 256/256")
            for name in ("ruby","cove"):
                send("execute in oceancanvas:canvas_"+name+" run forceload add 32 32")
            time.sleep(4)
            send("execute in oceancanvas:canvas_ruby run setblock 33 90 33 minecraft:gold_block")
            send("execute in oceancanvas:canvas_cove run setblock 33 90 33 minecraft:iron_block")
            confirm(blue+"expand 0 0 64 64","expansion scheduled")
        if mode=="recover":
            send("gamerule minecraft:spawn_mobs false")
            time.sleep(4)
            ruby="execute in oceancanvas:canvas_ruby run "
            send(ruby+"kill @e[type=!minecraft:player]")
            send("tick freeze")
            send(ruby+"setblock 33 90 33 minecraft:stone")
            send(ruby+"execute if block 33 90 33 minecraft:stone run say RUBY_CHANGED")
            expect("RUBY_CHANGED")
            confirm(red+"recover source 2 2 2 2","canvas_ruby Terrain transfer saved 1")
            send(ruby+"execute if block 33 90 33 minecraft:gold_block run say RUBY_RESTORED")
            send("execute in oceancanvas:canvas_cove if block 33 90 33 minecraft:iron_block run say COVE_INTACT")
            expect("RUBY_RESTORED");expect("COVE_INTACT")
        if mode=="verify":
            # A completed expansion does not emit another completion event after restart.
            task(blue+"status")
            expect("canvas_cove COMPLETE 400/400")
            command(red+"explain -1 -1","locked=true protectedBy=Bay quietBy=Bay")
            command(red+"status","canvas_ruby COMPLETE 64/64")
            for name,material in (("ruby","gold"),("cove","iron")):
                send(f"execute in oceancanvas:canvas_{name} if block 33 90 33 minecraft:{material}_block run say ISOLATED_{name}")
                expect("ISOLATED_"+name)
            confirm(red+"policy Bay clear","Policy saved")
            command(red+"explain -1 -1","locked=true protectedBy= quietBy= ")
            confirm(red+"unlock -1 -1","locks=0")
        if mode=="fault":
            root=lab/"world/dimensions/minecraft/overworld/data/minecraft"
            files=[root/"raids.dat",root/"chunk_tickets.dat"]
            send("tick sprint 400")
            expect("Sprint completed")
            saved=[f.read_bytes() for f in files]
            (lab/"inject-save-fault").touch()
            send("save-all flush")
            expect("OC test interrupted temporary write")
            for f in files:expect("Could not save data to "+f.name)
            expect("Saved the game")
            assert saved==[f.read_bytes() for f in files]
            assert not list(root.glob(".oc-save-*.tmp"))
            for f in files:nbtlib.load(f)
            print("ATOMIC RETENTION PASS")
            (lab/"inject-save-fault").unlink()
        send("save-all flush")
        expect("Saved the game")
    finally:
        if server.poll() is None:send("stop")
        server.wait(timeout=240)
assert server.returncode==0
if mode=="plans":
    assert nbtlib.load(cove)["data"]==cove_original
    migrated=nbtlib.load(ruby)["data"]
    assert migrated["objects"][0]["id"].startswith("v_") and len(migrated["referenceLayers"])==1
    print("DIMENSION MIGRATION PASS")
if mode in ("create","before","historical"):assert original==f.read_bytes()
print(mode,"PASS",hashlib.sha256((lab/"mods"/jar.name).read_bytes()).hexdigest())
