"""Saved Atlas acceptance in a new copy of the 500-block validation stage."""
from pathlib import Path
import shutil, subprocess, sys, time, re

base,lab,jar=map(lambda name:Path(name).resolve(),sys.argv[1:4])
import json
scale="4000" in sys.argv[4:]
lab.mkdir()
(lab/"mods").mkdir()
for file in (next((base/"mods").glob("fabric-api*.jar")),jar):
    shutil.copy2(file,lab/"mods")
for name in ["server.properties","eula.txt"]:
    shutil.copy2(base/name,lab)
shutil.copytree(base/"world",lab/"world",ignore=shutil.ignore_patterns("session.lock"))
import nbtlib as nbt
from hashlib import sha256
classic=lab/"world/data/oceancanvas"
classic.mkdir(parents=True,exist_ok=True)
sources={}
for name in ("operation_history","harness_evidence","job_scope_state","job_state","pregen_queue",
             "pregen_recovery_journal","restore_job_state","player_zones","protected_regions"):
    path=classic/(name+".dat")
    assert not path.exists()
    data=nbt.Compound(schema=nbt.Int(1),marker=nbt.String("Harbor-"+name))
    if name=="operation_history":
        data["entries"]=nbt.List[nbt.Compound]([nbt.Compound(epochMillis=nbt.Long(1),
            kind=nbt.String("Pregen"),detail=nbt.String("Harbor history"),requester=nbt.String("Test"))])
    nbt.File({"data":data},gzipped=True).save(path)
    sources[path]=sha256(path.read_bytes()).hexdigest()
init=lab/"harness.gradle"
init.write_text((base/"harness.gradle").read_text().replace(base.as_posix(),lab.as_posix()))
assert f"file('{lab.as_posix()}')" in init.read_text()
runtime=Path("runtime-src").resolve()
log=lab/"health.log"
def send(text):
    print(text,file=proc.stdin,flush=True)
def wait(pattern,offset=0):
    end=time.monotonic()+(1200 if scale else 240)
    while time.monotonic()<end and proc.poll() is None:
        data=log.read_text(errors="replace")
        if "failed=true" in data: raise RuntimeError("Saved search failed")
        result=re.search(pattern,data[offset:])
        if result:
            print(result.group(),flush=True)
            return offset+result.end(),result
        time.sleep(1)
    raise RuntimeError(pattern)
prefix="oceancanvas manager workflow atlas saved "
with log.open("w") as out:
    proc=subprocess.Popen([str(runtime/"gradlew.bat"),"--offline","-I",str(init),"acceptWorld"],
        cwd=runtime,stdin=subprocess.PIPE,text=True,stdout=out,stderr=subprocess.STDOUT)
    try:
        pos,_=wait(r"Done \(")
        records="oceancanvas manager workflow records"
        send(records)
        pos,m=wait(r"Convert 9 stores, [0-9]+ records, add 0 locks. Confirm ([a-f0-9]+)",pos)
        send(records+" "+m[1])
        pos,_=wait("Converted 9 stores into records-v1.jsonl",pos)
        index=lab/"world/oceancanvas-native/maintenance/records-v1.jsonl"
        rows=[json.loads(r) for r in index.read_text().splitlines()]
        assert any(r["collection"]=="operations" and r["data"]["detail"]=="Harbor history" for r in rows)
        assert sum(r["collection"]=="historicalState" for r in rows)==7
        for file in sources:assert "Harbor-"+file.stem in index.read_text()
        book=lab/"world/oceancanvas-native/projects-v1.json"
        assert not book.exists()
        send(prefix+"0 0 15")
        send(prefix+"cancel")
        pos,_=wait("Saved search cancelled",pos)
        send(prefix+"0 0 15")
        pos,_=wait(r"OC saved search examined=961 added=\d+ missing=0 invalid=0 failed=false",pos)
        send(prefix+"status")
        pos,m=wait(r"Saved preview (\d+) examined=961/961 missing=0 invalid=0 confirm ([0-9a-f-]+)",pos)
        count,token=int(m[1]),m[2]
        send(prefix+"confirm bad")
        pos,_=wait("Invalid saved preview",pos)
        assert not book.exists()
        send("forceload add 0 0")
        time.sleep(3)
        loaded="oceancanvas manager workflow atlas 0 0 0"
        send(loaded)
        pos,m=wait(r"Catalog 1 Atlas entries in 1 loaded chunks. Confirm ([a-f0-9-]+)",pos)
        send(loaded+" "+m[1])
        pos,_=wait("Catalog saved 1",pos)
        before=book.read_bytes()
        send(prefix+"confirm "+token)
        pos,_=wait("Project changed. Start a new search.",pos)
        assert book.read_bytes()==before
        send(prefix+"0 0 15")
        pos,_=wait(r"OC saved search examined=961 added=1 missing=0 invalid=0 failed=false",pos)
        send(prefix+"status")
        pos,m=wait(r"Saved preview 1 examined=961/961 missing=0 invalid=0 confirm ([0-9a-f-]+)",pos)
        send(prefix+"confirm "+m[1])
        pos,_=wait("Saved bookmarks 1",pos)
        original=book.read_bytes()
        data=json.loads(original)
        items=data["history"][0]["items"]
        assert count==len(items) and len({i["note"] for i in items})==count
        assert any(i["note"]=="Biome minecraft:ocean" for i in items)
        assert any(i["note"]=="Natural minecraft:mineshaft chunk 4 12" for i in items)
        send(prefix+"0 0 15")
        pos,_=wait("OC saved search examined=961 added=0 missing=0 invalid=0 failed=false",pos)
        send(prefix+"status")
        pos,_=wait("Saved preview 0 examined=961/961",pos)
        assert book.read_bytes()==original
    finally:
        if proc.poll() is None:
            send("stop")
            proc.wait(timeout=120)
    assert proc.returncode==0
    assert all(sha256(f.read_bytes()).hexdigest()==v for f,v in sources.items())
    assert book.read_bytes()==original
