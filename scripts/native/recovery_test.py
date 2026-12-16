from pathlib import Path
import subprocess,sys,time,queue,threading,hashlib,shutil
repo=Path(__file__).resolve().parents[2]
runtime=repo/'runtime-src'
lab=Path(sys.argv[1]).absolute()
width=int(sys.argv[2])
import uuid
crash='--crash' in sys.argv[5:]
tag='-Doc.disposable='+uuid.uuid4().hex
native='--native' in sys.argv[5:]
jar=Path(sys.argv[3]).resolve()
base=Path(sys.argv[4]).resolve()
(lab/'mods').mkdir(parents=True)
(lab/'config').mkdir()
for item in [jar,next((base/'mods').glob('fabric-api*.jar'))]:shutil.copy2(item,lab/'mods')
shutil.copy2(base/'eula.txt',lab)
(lab/'server.properties').write_text('level-name=world\nlevel-seed=4182026\nonline-mode=false\nserver-ip=127.0.0.1\nserver-port=0\nview-distance=2\nsimulation-distance=2\npause-when-empty-seconds=-1\nmax-tick-time=120000\n')
(lab/'config/oceancanvas.properties').write_text('canvasSize=20000\ncenterX=0\ncenterZ=0\npregenEnabled=true\noceanFloorY=-25\nbackupEnabled=true\n')
init=lab/'harness.gradle'
init.write_text(("""allprojects { afterEvaluate {
 tasks.register("acceptWorld",JavaExec) {
  classpath = configurations.runtimeClasspath
  mainClass = 'net.fabricmc.loader.impl.launch.knot.KnotServer'
  workingDir = file('"""+lab.as_posix()+"""')
  standardInput = System.in
  args "nogui"
  maxHeapSize="5G"
  jvmArgs "-Doceancanvas.production=true","-XX:ActiveProcessorCount=10","-XX:G1PeriodicGCInterval=3000"
 }
} }""").replace('"-Doceancanvas.production=true"',f'"-Doceancanvas.newSize={width}","-Doceancanvas.profile=overnight","-Doceancanvas.vegetation=true"' if native else '"-Doceancanvas.production=true"'))
if crash:
 init.write_text(init.read_text().replace('jvmArgs ',f'jvmArgs "{tag}",'))

print('Candidate',jar.name,hashlib.sha256(jar.read_bytes()).hexdigest(),flush=True)
for phase in (1,2):
 log=lab/f'phase{phase}.log'
 p=subprocess.Popen([str(runtime/'gradlew.bat'),'--offline','-I',str(init),'acceptWorld'],cwd=runtime,stdin=subprocess.PIPE,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,text=True,errors='replace')
 q=queue.Queue()
 def reader():
  with log.open('w',encoding='utf8') as f:
   for line in p.stdout:
    f.write(line);f.flush();q.put(line)
  q.put(None)
 t=threading.Thread(target=reader)
 t.start()
 def send(text):
  p.stdin.write(text+'\n');p.stdin.flush()
 def wait(text,seconds):
  deadline=time.monotonic()+seconds
  while time.monotonic()<deadline:
   line=q.get(timeout=max(1,deadline-time.monotonic()))
   if line is None:raise RuntimeError('Unexpected exit before '+text)
   if text in line:return
   if 'Unknown or incomplete command' in line or 'OC halted' in line:raise RuntimeError(line)
  raise TimeoutError(text)
 try:
  wait('PREGEN-ACCEPTANCE-START',180)
  if phase==1:
   time.sleep(3)
   send('oceancanvas pause')
   wait('OC PAUSED',30)
   time.sleep(6)
   send('oceancanvas status')
   wait('queued=0',60)
   send('oceancanvas resume')
   wait('OC RUNNING',30)
   time.sleep(1)
  else:
   wait('PREGEN-ACCEPTANCE-DONE',300)
 finally:
  if crash and phase==1 and p.poll() is None:
   # Only terminate the tagged Java process running our disposable world.
   command=f'''$target=@(Get-CimInstance Win32_Process -Filter "name='java.exe'" | Where-Object {{$_.CommandLine.Contains('{tag}') -and $_.CommandLine.Contains('KnotServer')}})
if ($target.Count -ne 1) {{exit 1}}
Stop-Process -Id $target[0].ProcessId -Force -ErrorAction Stop'''
   subprocess.run(['powershell','-NoProfile','-Command',command],check=True)
  elif p.poll() is None:send('stop')
  p.wait(timeout=180)
  t.join()
 assert (p.returncode!=0)==(crash and phase==1)
 receipt=lab/'world/oceancanvas-native/creation.saved'
 intent=receipt.with_name('creation.intent')
 if phase==1:
  original=intent.read_bytes()
  assert not receipt.exists()
 else:
  assert original==intent.read_bytes()==receipt.read_bytes()
 print('PASS interruption phase',phase)
