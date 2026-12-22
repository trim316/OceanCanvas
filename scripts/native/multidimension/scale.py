"""Launch a disposable maximum Studio lab from a previously copied native save."""
from pathlib import Path
import subprocess,sys,time,shutil,re,hashlib
lab,base,jar=map(lambda x:Path(x).resolve(),sys.argv[1:4])
runtime=Path('runtime-src').resolve()
assert lab!=base and (lab/'world').is_dir()
mods=lab/'mods'
mods.mkdir(exist_ok=True)
for p in (jar,next((base/'mods').glob('fabric-api*.jar'))):shutil.copy2(p,mods)
for name in ['eula.txt','server.properties']:shutil.copy2(base/name,lab)
packs=lab/'world/datapacks'
packs.mkdir(exist_ok=True)
studio=jar.parent/('OceanCanvas-Studio-'+jar.name.split('-')[1]+'.zip')
shutil.copy2(studio,packs)
init=lab/'server.gradle'
init.write_text((base/'harness.gradle').read_text().replace(base.as_posix(),lab.as_posix()))
dual="--dual" in sys.argv
if dual:
    from zipfile import ZipFile

    pack=packs/"OceanCanvas-extra-ruby.zip"
    if not pack.exists():
        with ZipFile(packs/studio.name) as source,ZipFile(pack,"x") as target:
            target.writestr("oceancanvas.width","20000")
            for key in source.namelist():
                target.writestr(key.replace("/studio.json","/canvas_ruby.json"),source.read(key))
    init.write_text(init.read_text().replace("5G","6G"))
    props=lab/"server.properties"
    props.write_text(props.read_text().replace("max-tick-time=120000","max-tick-time=240000"))
reopen="--reopen" in sys.argv
log=lab/('reopen.log' if reopen else 'scale.log')
def read():return log.read_text(errors='replace')
def send(text):
    server.stdin.write(text+'\n');server.stdin.flush()
def expect(pattern,limit):
    until=time.monotonic()+limit
    while time.monotonic()<until:
        lines=read()
        found=re.search(pattern,lines)
        if found:return found
        if 'Studio stopped' in lines or 'Maintenance refused' in lines or server.poll()!=None:raise RuntimeError(lines[-800:])
        time.sleep(1)
    raise TimeoutError(pattern)
with log.open('w') as out:
    server=subprocess.Popen([str(runtime/'gradlew.bat'),'--offline','-I',str(init),'acceptWorld'],cwd=runtime,stdin=subprocess.PIPE,text=True,stdout=out,stderr=subprocess.STDOUT)
    try:
        expect('Done \\(',240)
        cmd='oceancanvas manager workflow studio '
        send(cmd+'status')
        state=expect(r'Studio (IDLE|RUNNING|COMPLETE|PAUSED) \d+/1562500',60)[1]
        if "--edges" in sys.argv:
            elapsed=0
            assert state=="IDLE"
            for target in ("studio","canvas_ruby"):
                for x,z in ((-622,307),(-374,626)):
                    prefix=f"execute in oceancanvas:{target} run "
                    send(prefix+f"forceload add {x*16-48} {z*16-48} {x*16+48} {z*16+48}")
                    marker=f"LOADED_{target}_{x}"
                    for attempt in range(180):
                        send(prefix+f"execute if loaded {x*16} 40 {z*16} run say {marker}")
                        time.sleep(1)
                        if marker in read():break
                    else:raise AssertionError(marker)
            time.sleep(5)
        elif dual and not reopen:
            ruby="oceancanvas manager workflow dimension ruby "
            send(ruby+"status")
            other=expect(r'canvas_ruby (IDLE|RUNNING|COMPLETE|PAUSED) \d+/1562500',60)[1]
            stamp=lab/"start.txt"
            if not stamp.exists():stamp.write_text(str(time.time()))
            for job,phase in ((cmd,state),(ruby,other)):
                if phase=="IDLE":
                    send(job+"pregen")
                    n=1 if job==cmd or state!="IDLE" else 2
                    expect(r'(?s)(?:Confirm [0-9a-f]+.*?){'+str(n)+'}',120)
                    send(job+"pregen "+re.findall("Confirm ([0-9a-f]+)",read())[-1])
                if phase=="PAUSED":send(job+"resume")
            for label in ("Studio","canvas_ruby"):
                expect(label+" COMPLETE 1562500/1562500 queued=0",28800)
            elapsed=time.time()-float(stamp.read_text())
            (lab/"time.txt").write_text(str(elapsed)+" "+hashlib.sha256((mods/jar.name).read_bytes()).hexdigest())
        elif reopen:
            assert state=='COMPLETE'
            elapsed=0
            dimensions=["studio"]
            if dual:
                send("oceancanvas manager workflow dimension ruby status")
                expect("canvas_ruby COMPLETE 1562500/1562500 queued=0",60)
                dimensions.append("canvas_ruby")
            for target in dimensions:
                for x,z in ((0,0),(-10000,-10000),(9999,9999)):
                    prefix=f'execute in oceancanvas:{target} run '
                    send(prefix+f'forceload add {x} {z}')
                    marker=f'WATER_{x}_{z}_{target}'
                    for attempt in range(60):
                        send(prefix+f'execute if block {x} 55 {z} minecraft:water run say {marker}')
                        time.sleep(1)
                        if marker in read():break
                    else:raise AssertionError(marker)
                    send(prefix+f'forceload remove {x} {z}')
        else:
            if state=='IDLE':
                send(cmd+'pregen')
                token=expect(r'Confirm ([0-9a-f]+)',60)[1]
                started=time.time()
                (lab/'start.txt').write_text(str(started))
                send(cmd+'pregen '+token)
            elif state=='PAUSED':send(cmd+'resume')
            expect(r'Studio COMPLETE 1562500/1562500 queued=0',28800)
            elapsed=time.time()-float((lab/'start.txt').read_text())
            (lab/'time.txt').write_text(str(elapsed)+' '+hashlib.sha256((mods/jar.name).read_bytes()).hexdigest())
        send('save-all flush')
        expect('Saved the game',600)
    finally:
        if server.poll()==None:send('stop')
        server.wait(timeout=900)
assert server.returncode==0
print("REOPEN PASS" if reopen else "COMPLETE",elapsed)
