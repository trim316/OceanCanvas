"""Historical protection acceptance in a new copy of the 500-block validation stage."""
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
modern=lab/"world/dimensions/minecraft/overworld/data/oceancanvas"
modern.mkdir(parents=True,exist_ok=True)
def box(x,z,endX,endZ):
    return nbt.Compound({k:nbt.Int(v) for k,v in zip(
        ("minX","minY","minZ","maxX","maxY","maxZ"),(x,-64,z,endX,319,endZ))})
def write(path,data):
    nbt.File({"data":nbt.Compound(data)},gzipped=True).save(path)
def zone(name,active,**fields):
    return nbt.Compound(name=nbt.String(name),protectedNow=nbt.Byte(active),
                        bounds=box(-250,-250,249,249),**fields)
players=classic/"player_zones.dat"
structures=modern/"protected_regions.dat"
write(players,dict(zones=nbt.List[nbt.Compound]([
    zone("Pier",1,chunks=nbt.LongArray([-1])),
    zone("Jetty",1,chunkRuns=nbt.List[nbt.Compound]([nbt.Compound(z=nbt.Int(-1),minX=nbt.Int(0),maxX=nbt.Int(14))])),
    zone("Cove",1,shapeVertices=nbt.IntArray([0,0,32,0,32,16,16,16,16,32,0,32])),zone("Dormant",0)])))
write(structures,dict(protectedRegions=nbt.List[nbt.Compound]([box(-8,8,-1,12),box(300,10,360,15)])))
locks=lab/"world/oceancanvas-native/protected.chunks"
assert not locks.exists()
sources={f:sha256(f.read_bytes()).hexdigest() for f in (players,structures)}
init=lab/"harness.gradle"
init.write_text((base/"harness.gradle").read_text().replace(base.as_posix(),lab.as_posix()))
assert f"file('{lab.as_posix()}')" in init.read_text()
runtime=Path("runtime-src").resolve()
log=lab/"health.log"
def send(text):
    print(text,file=proc.stdin,flush=True)
def wait(pattern,offset=0):
    end=time.monotonic()+(1200 if scale else 150)
    while time.monotonic()<end and proc.poll() is None:
        data=log.read_text(errors="replace")
        if "failed=true" in data: raise RuntimeError("Saved search failed")
        result=re.search(pattern,data[offset:])
        if result:
            print(result.group(),flush=True)
            return offset+result.end(),result
        time.sleep(1)
    raise RuntimeError(pattern)
prefix="oceancanvas manager workflow safeguards precise"
def run(restart):
    global proc,log
    log=lab/("restart.log" if restart else "health.log")
    with log.open("w") as out:
        proc=subprocess.Popen([str(runtime/"gradlew.bat"),"--offline","-I",str(init),"acceptWorld"],
            cwd=runtime,stdin=subprocess.PIPE,text=True,stdout=out,stderr=subprocess.STDOUT)
        try:
            pos,_=wait(r"Done \(")
            send(prefix)
            if not restart:
                pos,m=wait(r"Add 20 chunk locks.*Confirm ([0-9a-f]+)",pos)
                token=m[1]
                for x,z,state in [(0,0,"proposed"),(1,1,"not proposed"),(-1,-1,"proposed")]:
                    send(f"{prefix} check {x} {z}")
                    pos,_=wait(f"Chunk {x} {z} {state}",pos)
                saved=players.read_bytes()
                write(players,dict(zones=nbt.List[nbt.Compound]([zone("Changed",1)])))
                send(prefix+" confirm "+token)
                pos,_=wait("Stale chunk protection preview",pos)
                assert not locks.exists()
                write(players,dict(zones=nbt.String("broken")))
                send(prefix)
                pos,_=wait("Invalid zones",pos)
                assert not locks.exists()
                players.write_bytes(saved)
                send(prefix+" confirm "+token)
                pos,_=wait("Added 20 historical chunk locks",pos)
                send(prefix)
            wait("No additional chunk locks",pos)
        finally:
            if proc.poll() is None:
                send("stop")
                proc.wait(timeout=120)
        assert proc.returncode==0
    import struct,zlib
    raw=locks.read_bytes()
    assert struct.unpack(">IQ",raw[:12])==(1,zlib.crc32(raw[12:]))
    bits=int.from_bytes(raw[12:],"little")
    expected={(x,-1) for x in range(-1,15)}|{(-1,0),(0,0),(0,1),(1,0)}
    assert bits==sum(1<<((z+625)*1250+x+625) for x,z in expected)
    assert not locks.with_name("protected.regions").exists()
    assert all(sha256(f.read_bytes()).hexdigest()==v for f,v in sources.items())
run(False)
run(True)
print("PROTECTION RESTART PASS")
