"""Launch a disposable copy of a stopped stage with its original server settings."""
from pathlib import Path
import sys, subprocess, shutil, hashlib, json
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
  send('forceload remove 0 0')
  time.sleep(2)
 finally:
  if proc.poll() is None:send('stop')
  if proc.wait(timeout=180):raise RuntimeError('shutdown failed')
log=(dst/'restart.log').read_text()
n=props['verifiedFullAndLit']
for token in ['OC native COMPLETE '+n+'/'+n,'OC-WATER-PASS','OC-FLOOR-PASS','OC-BIOME-PASS','All dimensions are saved','BUILD SUCCESSFUL']:
 assert token in log,token
assert 'PREGEN-ACCEPTANCE-START' not in log and 'OC halted' not in log and sha(receipt)==props['creationSha256']
print('Restart passed',props['worldUuid'],sha(dst/'restart.log'))
