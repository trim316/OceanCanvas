"""Overnight scheduler acceptance in a new copy of the 500-block validation stage."""
from pathlib import Path
import shutil, subprocess, sys, time, re

base,lab,jar=map(lambda name:Path(name).resolve(),sys.argv[1:4])
import json
maximum="20000" in sys.argv[4:]
scale="4000" in sys.argv[4:]
lab.mkdir()
(lab/"mods").mkdir()
for file in (next((base/"mods").glob("fabric-api*.jar")),jar):
    shutil.copy2(file,lab/"mods")
for name in ["server.properties","eula.txt"]:
    shutil.copy2(base/name,lab)
fresh="fresh" in sys.argv[4:]
if not fresh:shutil.copytree(base/"world",lab/"world",ignore=shutil.ignore_patterns("session.lock"))
init=lab/"harness.gradle"
init.write_text((base/"harness.gradle").read_text().replace(base.as_posix(),lab.as_posix()))
assert f"file('{lab.as_posix()}')" in init.read_text()
runtime=Path("runtime-src").resolve()
log=lab/"health.log"
def send(text):
    print(text,file=proc.stdin,flush=True)
def wait(pattern,offset=0):
    last=time.monotonic()
    end=time.monotonic()+(28800 if maximum else 1200 if scale else 150)
    while time.monotonic()<end and proc.poll() is None:
        data=log.read_text(errors="replace")
        if "failed=true" in data: raise RuntimeError("Saved search failed")
        result=re.search(pattern,data[offset:])
        if result:
            print(result.group(),flush=True)
            return offset+result.end(),result
        if maximum and time.monotonic()-last>=300:
            send(prefix+"status")
            last=time.monotonic()
        time.sleep(3 if maximum else 0.2)
    raise RuntimeError(pattern)
prefix="oceancanvas manager workflow overnight "
root=lab/"world/oceancanvas-native/maintenance"
job=root/"overnight.job"
report=root/"overnight.report"
assert not job.exists() and not report.exists()

def run(stage):
    global proc,log
    log=lab/(stage+".log")
    with log.open("w") as out:
        proc=subprocess.Popen([str(runtime/"gradlew.bat"),"--offline","-I",str(init),"acceptWorld"],
            cwd=runtime,stdin=subprocess.PIPE,text=True,stdout=out,stderr=subprocess.STDOUT)
        try:
            pos,_=wait(r"Done \(")
            if stage=="recurring":
                base="oceancanvas manager workflow "
                send(base+"add dailyCheck 0 1440 deep")
                pos,_=wait("Scheduled dailyCheck",pos)
                pos,_=wait("OC deep report dailyCheck .*issues=0 missing=0 columns=185856",pos)
                schedule=json.loads((root/"dailyCheck.job").read_text())
                assert schedule["period"]==86400000
                assert abs(schedule["due"]-time.time()*1000-86400000)<30000
                send(base+"cancel dailyCheck")
                pos,_=wait("Cancelled dailyCheck",pos)
                assert not (root/"dailyCheck.job").exists()
                assert (root/"dailyCheck.report").exists()
            elif stage=="fresh":
                send(prefix+"queue")
                send(prefix+"status")
                pos,_=wait(r"Overnight waiting. (RUNNING|READY)",pos)
                send(prefix+"cancel")
                pos,_=wait("Overnight cancelled",pos)
                assert not job.exists() and not report.exists()
                send(prefix+"queue")
                pos,_=wait("Overnight queued",pos)
                size=1562500 if maximum else 62500 if scale else 1024
                pos,_=wait(f"OC finished COMPLETE {size}/{size}",pos)
                pos,_=wait(r"OC deep report overnight .*Stored complete checked=\d+ skipped=\d+ issues=0 missing=0 columns=\d+",pos)
                assert report.exists() and not job.exists()
                counts=dict(re.findall(r"(\w+)=(\d+)",report.read_text()))
                assert int(counts["checked"])+int(counts["skipped"])==size
                assert int(counts["columns"])==256*int(counts["checked"])
                assert not (root/"overnight.survey").exists()
            elif stage=="queue":
                send(prefix+"queue")
                send(prefix+"queue")
                pos,_=wait("Overnight already queued",pos)
                for _ in range(15):
                    send(prefix+"status")
                    time.sleep(0.25)
                    if "Overnight Stored" in log.read_text(errors="replace"):break
                pos,_=wait("Overnight Stored",pos)
                send("oceancanvas manager health scan cancel")
                pos,_=wait("Scheduled scan active",pos)
                pos,_=wait("OC survey checkpoint ",pos)
                assert job.exists()
            elif stage=="resume":
                pos,_=wait(r"OC survey resumed [1-9][0-9]*/1024",pos)
                pos,_=wait("OC deep report overnight .*Stored complete checked=726 skipped=298 issues=0 missing=0 columns=185856",pos)
                send(prefix+"status")
                pos,_=wait("System chat: .*Stored complete checked=726 skipped=298 issues=0 missing=0 columns=185856",pos)
                assert not job.exists()
            else:
                send(prefix+"status")
                wait("System chat: .*Stored complete checked=726 skipped=298 issues=0 missing=0 columns=185856",pos)
        finally:
            if proc.poll() is None:
                send("stop")
                proc.wait(timeout=120)
        assert proc.returncode==0

if "recurring" in sys.argv[4:]:
    run("recurring")
    print("RECURRING PASS")
    sys.exit(0)
if fresh:
    run("fresh")
    print("POSTGEN PASS")
    sys.exit(0)
run("queue")
assert job.exists() and not report.exists()
run("resume")
original=report.read_bytes()
run("readback")
assert report.read_bytes()==original
assert len((root/"overnight.log").read_text().splitlines())==1
print("OVERNIGHT RESTART PASS")
