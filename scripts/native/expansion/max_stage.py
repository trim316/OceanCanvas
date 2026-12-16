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
shutil.copytree(base/'world',lab/'world')
shutil.copy2(base/'eula.txt',lab)

import uuid,re
native=lab/'world/oceancanvas-native'
assert (native/'expand-1.txt').read_text().splitlines()[-1]=='0 0 390 0'
parent=uuid.UUID(bytes=(native/'expansion-1/creation.saved').read_bytes()[4:20])
(native/'expand-2.txt').write_text(str(parent)+'\n9750 9750 9360 9750')
(lab/'server.properties').write_text(f'level-name=world\nlevel-seed=4182026\nserver-ip=127.0.0.1\nserver-port={port}\nonline-mode=true\nwhite-list=true\nview-distance=2\nsimulation-distance=2\npause-when-empty-seconds=-1\n')
marker='-Doc.disposable='+uuid.uuid4().hex
init=lab/'server.gradle'
init.write_text((base/'server.gradle').read_text().replace(base.as_posix(),lab.as_posix()).replace('2G','5G').replace('jvmArgs ',f'jvmArgs "{marker}",'))
print(hashlib.sha256(jar.read_bytes()).hexdigest(),flush=True)
for stage in ['interrupt','recover','reopen']:
    logfile=lab/(stage+'.log')
    with logfile.open('w') as out:
        proc=subprocess.Popen([str(runtime/'gradlew.bat'),'--offline','-I',str(init),'acceptWorld'],cwd=runtime,stdin=subprocess.PIPE,text=True,stdout=out,stderr=subprocess.STDOUT)
        try:
            while True:
                time.sleep(2)
                with logfile.open('rb') as f:
                    f.seek(max(0,logfile.stat().st_size-32768))
                    log=f.read().decode(errors='replace')
                assert proc.poll() is None and 'OC halted' not in log,stage
                if stage=='interrupt' and 'OC progress RUNNING 4096/' in log:
                    command=("$p=@(Get-CimInstance Win32_Process -Filter \"Name='java.exe'\" | Where-Object {$_.CommandLine.Contains('"+marker+"') -and $_.CommandLine.Contains('KnotServer')}); if($p.Count -ne 1){throw 'ambiguous disposable process'}; Stop-Process -Id $p[0].ProcessId -Force")
                    subprocess.run(['powershell','-NoProfile','-Command',command],check=True)
                    proc.wait(timeout=120)
                    assert not (native/'expansion-2/creation.saved').exists()
                    print('forced interruption before receipt',flush=True)
                    break
                if stage=='recover' and 'OC finished COMPLETE' in log:break
                if stage=='reopen' and 'OC native COMPLETE' in log and 'Done (' in log:break
        finally:
            if proc.poll() is None:
                proc.stdin.write('stop\n');proc.stdin.flush();proc.wait(timeout=240)
    if stage!='interrupt':assert proc.returncode==0
    print(stage,flush=True)
