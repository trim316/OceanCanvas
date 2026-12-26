"""Run against a disposable copy of a completed, default 500-block or 4000/20000-block save."""
from pathlib import Path
import shutil, subprocess, sys, time, re

base,lab,jar=map(lambda name:Path(name).resolve(),sys.argv[1:4])
deep="deep" in sys.argv[4:]
large="20000" in sys.argv[4:]
scale=large or "4000" in sys.argv[4:]
lab.mkdir()
(lab/"mods").mkdir()
for file in (next((base/"mods").glob("fabric-api*.jar")),jar):
    shutil.copy2(file,lab/"mods")
for name in ["server.properties","eula.txt"]:
    shutil.copy2(base/name,lab)
shutil.copytree(base/"world",lab/"world",ignore=shutil.ignore_patterns("session.lock"))
init=lab/"harness.gradle"
init.write_text((base/"harness.gradle").read_text().replace(base.as_posix(),lab.as_posix()))
assert f"file('{lab.as_posix()}')" in init.read_text()
runtime=Path("runtime-src").resolve()
log=lab/"health.log"
def send(text):
    print(text,file=proc.stdin,flush=True)
def wait(pattern,offset=0):
    last=time.monotonic()
    end=time.monotonic()+(14400 if large else 1200 if scale else 240)
    while time.monotonic()<end and proc.poll() is None:
        data=log.read_text(errors="replace")
        result=re.search(pattern,data[offset:])
        if result:
            print(result.group(),flush=True)
            return offset+result.end(),result
        if large and time.monotonic()-last>120:
            send("oceancanvas manager health status")
            last=time.monotonic()
        time.sleep(2 if large else 1)
    raise RuntimeError(pattern)
scan="oceancanvas manager health scan "+("deep" if deep else "stored")
with log.open("w") as out:
    proc=subprocess.Popen([str(runtime/"gradlew.bat"),"--offline","-I",str(init),"acceptWorld"],
        cwd=runtime,stdin=subprocess.PIPE,text=True,stdout=out,stderr=subprocess.STDOUT)
    try:
        pos,_=wait(r"Done \(")
        send(scan)
        send("oceancanvas manager health scan cancel")
        pos,_=wait("Stored scan cancelled",pos)
        send(scan)
        pos,m=wait(r"OC stored health Stored complete checked=(\d+) skipped=(\d+) issues=0 columns=(\d+) missing=0",pos)
        count,skip,columns=map(int,m.groups())
        assert count>0 and count+skip==(1562500 if large else 62500 if scale else 1024) and columns==(256 if deep else 4)*count
        if not scale:
            send("forceload add 0 0")
            time.sleep(3)
            send("setblock 5 40 3 minecraft:stone" if deep else "setblock 0 40 0 minecraft:stone")
            send("save-all flush")
            pos,_=wait("Saved the game",pos)
            send(scan)
            pos,_=wait(r"OC stored health Stored complete .*issues=1 .*first=Floor chunk 0 0",pos)
            if deep:
                send("oceancanvas manager health result 0 0")
                wait("Last stored survey chunk 0 0 - Unexpected terrain",pos)
    finally:
        if proc.poll() is None:
            send("stop")
            proc.wait(timeout=120)
    assert proc.returncode==0
