"""Verify an isolated, stopped native production-stage save and its installed binary."""
import hashlib
import json
from pathlib import Path
import re
import subprocess
import sys
import uuid
import zipfile

def require(ok, description):
    if not ok:
        raise ValueError(description)

def sha(path):
    with path.open('rb') as f:
        return hashlib.file_digest(f, 'sha256').hexdigest()

def verify(root, jar, width, out):
    require(width in (500, 4000, 5000, 20000), 'unexpected stage size')
    count = (2 * ((width + 31) // 32)) ** 2
    require(sha(jar) == sha(root / 'mods' / jar.name), 'installed JAR mismatch')
    with zipfile.ZipFile(jar) as z:
        version = json.loads(z.read('fabric.mod.json'))['version']
        for name in ('mod/pregen/PregenManager', 'mod/pregen/PregenManager$NativeJob',
                     'mod/pregen/PregenManager$Pacer', 'mod/worldgen/OceanCanvasSurfaceFlattener',
                     'v2/NativeCanvas', 'v2/PartialEdge'):
            require('net/oceancanvas/'+name+'.class' in z.namelist(), 'missing class '+name)
        require(not any('BoundaryProbe' in n or 'GuardianTest' in n for n in z.namelist()), 'test fixture in JAR')
    require(version.startswith(('26.2-','26.4.1-')), 'wrong Minecraft version')
    mc,build=version.split('-',1)
    log=root/'console.log'
    text=log.read_text(encoding='utf8')
    require('BUILD SUCCESSFUL' in text and text.count('Starting minecraft server version '+mc)==1, 'shutdown or launch count')
    require(text.count('PREGEN-ACCEPTANCE-START')==text.count('PREGEN-ACCEPTANCE-DONE')==1, 'ambiguous run')
    require(f'OC native READY 0/{count}' in text and 'OC halted' not in text, 'job state')
    shutdown=text.split('PREGEN-ACCEPTANCE-DONE')[1]
    saved='All dimensions are saved' in shutdown
    if mc=='26.4.1':
        saved='Saved the game' in shutdown and 'Stopping server' in shutdown and 'Saving worlds' in shutdown and 'minecraft:overworld' in shutdown and 'Could not save' not in shutdown
    require(saved, 'no shutdown save evidence')
    meta=root/'world/oceancanvas-native'
    intent=(meta/'creation.intent').read_bytes()
    require(intent==(meta/'creation.saved').read_bytes(), 'intent does not match save receipt')
    job=str(uuid.UUID(bytes=intent[4:20]))
    bundle=meta/('native-diagnostics-'+job+'.zip')
    with zipfile.ZipFile(bundle) as z:
        raw=z.read('generation.properties').decode('latin1')
        props=dict(line.split('=',1) for line in raw.splitlines() if line and not line.startswith('#'))
    for key,val in dict(build=build,worldUuid=job,jarSha256=sha(jar),creationSha256=sha(meta/'creation.intent'),
            verifiedFullAndLit=count,widthBlocks=width,outstandingChunks=0,outstandingTickets=0,
            path='PregenManager.NativeJob').items():
        require(props.get(key)==str(val), 'failed runtime observation '+key)
    telemetry=json.loads((root/'acceptance.json').read_text())
    require(telemetry['passed'] and telemetry['world_uuid']==job and telemetry['log_sha256']==sha(log)
            and telemetry['authoritative_completion_chunks']==count and telemetry['builds_seen']==[build]
            and telemetry['start_size_blocks']==[width,width] and telemetry['start_center_blocks']==[0,0],
            'telemetry failed or misbound')
    ms=int(props['elapsedMillis'])
    require(0 < ms <= int(re.search(r'OC finished COMPLETE .*?elapsedMs=(\d+)',text)[1]),'invalid clock')
    if width==4000:require(ms<600000,'4k duration')
    if width==20000:require(ms<=28800000,'20k duration')
    result=subprocess.run([sys.executable,str(Path(__file__).with_name('check_native_save.py')),
            str(root/'world'),str(width),str(log)],check=True,text=True,stdout=subprocess.PIPE)
    require('PASS '+str(count)+' FULL' in result.stdout, 'save audit failed')
    out.mkdir(parents=True,exist_ok=True)
    (out/'observations.zip').write_bytes(bundle.read_bytes())
    (out/'save-audit.txt').write_bytes(result.stdout.encode())
    report=dict(properties=props,observationsSha256=sha(bundle),auditSha256=sha(out/'save-audit.txt'),
            telemetry={k:v for k,v in telemetry.items() if k!='log'},generationLogSha256=sha(log),
            elapsedThroughReceiptMs=int(re.search(r'OC finished COMPLETE .*?elapsedMs=(\d+)',text)[1]))
    if width==4000:require(report['elapsedThroughReceiptMs']<600000,'4k receipt time')
    if width==20000:require(report['elapsedThroughReceiptMs']<=28800000,'20k receipt time')
    (out/'report.json').write_bytes((json.dumps(report,indent=2,sort_keys=True)+'\n').encode())
    print('Verified native generation stage',width,job,ms,sha(jar))

if __name__=='__main__':
    verify(Path(sys.argv[1]),Path(sys.argv[2]),int(sys.argv[3]),Path(sys.argv[4]))
