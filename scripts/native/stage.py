from pathlib import Path
import subprocess,sys,time,queue,threading,hashlib,shutil
repo=Path(__file__).resolve().parents[2]
runtime=repo/'runtime-src'
lab=Path(sys.argv[1]).absolute()
width=int(sys.argv[2])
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
if "--ordered" in sys.argv[5:]:
 assert native
 init.write_text(init.read_text().replace('jvmArgs ', 'jvmArgs "-Dmax.bg.threads=1",'))
log=lab/'console.log'
print('Candidate',jar.name,hashlib.sha256(jar.read_bytes()).hexdigest(),flush=True)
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
 wait('Done (',180)
 if not native:send(f'oceancanvas pregen start {width//2} 0 0 confirm')
 wait('PREGEN-ACCEPTANCE-START',90)
 if "--forecast" in sys.argv[5:]:
  for _ in range(18 if width>=4000 else 6):
   send('oceancanvas manager forecast')
   wait('BG 1 ' if "--ordered" in sys.argv[5:] else 'BG ',60)
   time.sleep(2.25)
 wait('PREGEN-ACCEPTANCE-DONE',1800 if width==500 else 28800)
 if not native:
  send('oceancanvas diagnostics')
  wait('Diagnostic bundle ',120)
 send('save-all flush')
finally:
 if p.poll() is None:
  try:send('stop')
  except OSError:pass
 p.wait(timeout=300);t.join()
assert p.returncode==0
subprocess.run([sys.executable,str(repo/'scripts/native/production-acceptance.py'),str(log),'--expected-build','v'+jar.stem.rsplit('-v',1)[1],'--expected-chunks',str((2*((width//2+15)//16))**2),'--expected-size-blocks',str(width),'--expected-center-x','0','--expected-center-z','0','--require-start','--require-completion','--scope-latest-run','--require-structured-evidence','--json-output',str(lab/'acceptance.json')]+(['--max-hours','8'] if width==20000 else []),check=True)
