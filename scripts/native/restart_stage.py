"""Launch a disposable copy of a stopped stage with its original server settings."""
from pathlib import Path
import sys, subprocess, shutil, hashlib, json, re
src,dst,report=map(Path,sys.argv[1:])
data=json.loads(report.read_text())
props=data['properties']
def sha(p):return hashlib.sha256(p.read_bytes()).hexdigest()
if not __debug__:raise RuntimeError('Assertions required')
assert sha(src/'console.log')==data['generationLogSha256']
dst.mkdir()
for name in ('world','mods','config'):shutil.copytree(src/name,dst/name)
for name in ('server.properties','eula.txt'):shutil.copy2(src/name,dst/name)
jar,=(dst/'mods').glob('oceancanvas*.jar')
assert sha(jar)==props['jarSha256']
receipt=dst/'world/oceancanvas-native/creation.saved'
assert sha(receipt)==props['creationSha256']
init=dst/'restart.gradle'
old=(src/'harness.gradle').read_text()
assert old.count(src.as_posix())==1
init.write_text(old.replace(src.as_posix(),dst.as_posix()))
runtime=Path(__file__).resolve().parents[2]/'runtime-src'
commands=['oceancanvas status','execute if block 0 62 0 minecraft:water run say OC-WATER-PASS','execute if block 0 40 0 minecraft:sand run say OC-FLOOR-PASS','execute if biome 0 62 0 minecraft:ocean run say OC-BIOME-PASS','stop']
with (dst/'restart.log').open('w') as f:
 import time
 proc=subprocess.Popen([str(runtime/'gradlew.bat'),'--offline','-I',str(init),'acceptWorld'],cwd=runtime,stdin=subprocess.PIPE,text=True,stdout=f,stderr=subprocess.STDOUT)
 def send(cmd):
  proc.stdin.write(cmd+'\n')
  proc.stdin.flush()
 try:
  for _ in range(180):
   if 'Done (' in (dst/'restart.log').read_text():break
   if proc.poll() is not None:raise RuntimeError('startup failed')
   time.sleep(1)
  else:raise TimeoutError('startup')
  time.sleep(2)
  send('forceload add 0 0')
  time.sleep(8)
  for command in commands[:-1]:send(command)
  if props['build'] in ('v253.125.54.5','v253.125.75.0') and props['widthBlocks']=='20000':
   def wait_for(pattern):
    for _ in range(180):
     match=re.search(pattern,(dst/'restart.log').read_text())
     if match:return match
     time.sleep(.5)
    raise TimeoutError(pattern)
   for kind in ['monument','shipwreck']:
    send('execute positioned 0 62 0 run locate structure minecraft:'+kind)
    wait_for('nearest minecraft:'+kind+' is at')
   send('oceancanvas manager')
   revision=wait_for(r'protected=0 restored=0 revision=([0-9a-f-]+)')[1]
   send('oceancanvas manager protect -20 -20 '+revision)
   new=wait_for(r'Region -20 -20 protected .*protected=1 restored=0 revision=([0-9a-f-]+)')[1]
   send('oceancanvas manager unlock -20 -20 '+revision)
   wait_for(r'Stale selection.*protected=1')
   send('oceancanvas manager unlock -20 -20 '+new)
   wait_for(r'Region -20 -20 unlocked .*protected=0')
  send('forceload remove 0 0')
  time.sleep(2)
 finally:
  if proc.poll() is None:send('stop')
  if proc.wait(timeout=180):raise RuntimeError('shutdown failed')
log=(dst/'restart.log').read_text()
n=props['verifiedFullAndLit']
for token in ['OC native COMPLETE '+n+'/'+n,'OC-WATER-PASS','OC-FLOOR-PASS','OC-BIOME-PASS','Saving worlds' if props['build']=='v253.125.75.0' else 'All dimensions are saved','BUILD SUCCESSFUL']:
 assert token in log,token
assert 'PREGEN-ACCEPTANCE-START' not in log and 'OC halted' not in log and sha(receipt)==props['creationSha256']
print('Restart passed',props['worldUuid'],sha(dst/'restart.log'))
