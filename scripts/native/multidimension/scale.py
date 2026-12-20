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
shutil.copy2('release/v1.14/OceanCanvas-Studio-26.2.zip',packs)
init=lab/'server.gradle'
init.write_text((base/'harness.gradle').read_text().replace(base.as_posix(),lab.as_posix()))
reopen=sys.argv[4:]==['--reopen']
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
        if reopen:
            assert state=='COMPLETE'
            elapsed=0
            for x,z in ((0,0),(-10000,-10000),(9999,9999)):
                prefix='execute in oceancanvas:studio run '
                send(prefix+f'forceload add {x} {z}')
                marker=f'WATER_{x}_{z}'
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
