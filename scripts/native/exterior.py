"""Compare a fresh 500 or 4000 canvas probe against a same-seed control with no OceanCanvas."""
from pathlib import Path
import sys, subprocess, shutil, io, zlib, struct, hashlib
import numpy as np
import nbtlib
if not __debug__: raise RuntimeError("Assertions required")
src,root=map(lambda v:Path(v).resolve(),sys.argv[1:3])
runtime=Path("runtime-src").resolve()
points=[(125,0),(-126,0),(0,125),(0,-126),(128,128),(-128,-128),(125,124),(-126,-125)]
if "-Doceancanvas.newSize=500\"" in (src/"harness.gradle").read_text():
    points=[(16,0),(-17,0),(0,16),(0,-17),(16,16),(-17,-17),(30,0),(-31,0)]
else:
    assert "-Doceancanvas.newSize=4000\"" in (src/"harness.gradle").read_text()
def generate(lab,active):
    (lab/"mods").mkdir(parents=True)
    for f in ("server.properties","eula.txt"): shutil.copy2(src/f,lab)
    for f in (src/"mods").glob("*.jar"):
        if active or f.name.startswith("fabric-api"):shutil.copy2(f,lab/"mods")
    shutil.copy2(root/"mods/guardian-test.jar",lab/"mods/exterior-test.jar")
    init=lab/"compare.gradle"
    config=(src/"harness.gradle").read_text().replace(src.as_posix(),lab.as_posix()).replace("5G","2G")
    config=config.replace('"-Dmax.bg.threads=1",','')
    init.write_text(config if "--parallel" in sys.argv else config.replace("jvmArgs ", 'jvmArgs "-Dmax.bg.threads=1",'))
    log=lab/"server.log"
    with log.open("w") as out:
        subprocess.run([str(runtime/"gradlew.bat"),"--offline","-I",str(init),"acceptWorld"],cwd=runtime,stdout=out,stderr=subprocess.STDOUT,check=True,timeout=420)
    assert "ORDERED_DONE" in log.read_text()
def read(lab,x,z):
    data=(lab/f"world/dimensions/minecraft/overworld/region/r.{x>>5}.{z>>5}.mca").read_bytes()
    i=4*((x&31)+32*(z&31))
    off=int.from_bytes(data[i:i+3],"big")*4096
    assert off>=8192
    size,codec=struct.unpack_from(">IB",data,off)
    assert codec==2
    return nbtlib.File.parse(io.BytesIO(zlib.decompress(data[off+5:off+4+size])))
a,b=root/"vanilla",root/"canvas"
if "--compare" not in sys.argv:
    root.mkdir()
    code=root/"src"
    code.mkdir()
    (code/"fabric.mod.json").write_text((Path(__file__).parent/"guardian/fabric.mod.json").read_text().replace("guardian_test","exterior_test"))
    calls="".join(f"s.overworld().getChunk({x},{z});" for x,z in points)
    (code/"GuardianTest.java").write_text("""package oceancanvas.tests;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
public class GuardianTest implements ModInitializer {
    public void onInitialize() {
        ServerLifecycleEvents.SERVER_STARTED.register(s -> {
            try {
                """+calls+"""
                System.out.println("ORDERED_DONE");
            } finally { s.halt(false); }
        });
    }
}""")
    build=root/"probe.gradle"
    build.write_text((Path(__file__).parent/"guardian/probe.gradle").read_text().replace("../scripts/native/guardian",code.as_posix()))
    subprocess.run([str(runtime/"gradlew.bat"),"--offline","-I",str(build),"-Dguardian.lab="+root.as_posix(),"guardianJar"],cwd=runtime,check=True)
    generate(a,False)
    generate(b,"--control" not in sys.argv)
def cells(tag,biome):
    palette=[str(v) if isinstance(v,str) else v.snbt() for v in tag["palette"]]
    if len(palette)==1:return np.full(4096,palette[0],dtype=object)
    bits=max(1 if biome else 4,(len(palette)-1).bit_length())
    shifts=np.arange(64//bits,dtype=np.uint64)*bits
    indices=((np.array(tag["data"],dtype=np.int64).view(np.uint64)[:,None]>>shifts)&((1<<bits)-1)).flatten()[:4096]
    return np.asarray(palette,dtype=object)[indices]
if "--control" in sys.argv:
    assert not list((b/"mods").glob("oceancanvas*.jar"))
    print("Two independent vanilla controls")
else:
    jar,=(b/"mods").glob("oceancanvas*.jar")
    print("candidate",hashlib.sha256(jar.read_bytes()).hexdigest())
assert not list((a/"mods").glob("oceancanvas*.jar"))
controls=[a]
if "--replicates" in sys.argv:
    assert "--compare" in sys.argv and "--parallel" not in sys.argv
    controls.extend(Path(entry) for entry in sys.argv[sys.argv.index("--replicates")+1:])
    assert len(controls)>1
for lab in controls+[b]:
    log=(lab/"server.log").read_text()
    assert "ORDERED_DONE" in log and "BUILD SUCCESSFUL" in log
    assert "Detected unsafe terrain read" not in log
    if lab in controls:
        assert sorted(f.name for f in (lab/"mods").glob("*.jar"))==["exterior-test.jar","fabric-api-0.170.0+26.4.1.jar"]
        from zipfile import ZipFile
        with ZipFile(lab/"mods/exterior-test.jar") as probe, ZipFile(b/"mods/exterior-test.jar") as target:
            assert probe.namelist()==target.namelist()
            assert all(probe.read(n)==target.read(n) for n in probe.namelist())
    assert ("max.bg.threads=1" in (lab/"compare.gradle").read_text()) == ("--parallel" not in sys.argv)
def settings(lab):
    return [s for s in (lab/"server.properties").read_text().splitlines() if not s.startswith("#")]
def compare(control,x,z):
    u,v=read(control,x,z),read(b,x,z)
    assert u["status"]==v["status"]=="minecraft:full" and u["isLightOn"] and v["isLightOn"]
    counts=[]
    for key in ("block_states","biomes"):
        changes=0
        sections=0
        for i,j in zip(u["sections"],v["sections"],strict=True):
            assert i["Y"]==j["Y"] and (key in i)==(key in j)
            if key not in i:continue
            l,r=cells(i[key],key=="biomes"),cells(j[key],key=="biomes")
            assert len(l)==len(r)==4096
            changes+=int((l!=r).sum())
            sections+=1
        assert sections==24
        counts.append(changes)
    assert counts[1]==0 and u["structures"]==v["structures"],(x,z,counts)
    return counts[0],u["Heightmaps"]==v["Heightmaps"]

matches=0
for i,control in enumerate(controls):
    assert settings(control)==settings(b)
    differences=0
    for x,z in points:
        blocks,heights=compare(control,x,z)
        if blocks or not heights:differences+=1
        print("comparison",i,x,z,blocks,"blocks changed, heights equal",heights)
    if differences==0:matches+=1
print("Full eight-chunk matches",matches,"of",len(controls))
if "--parallel" not in sys.argv:
    assert matches>0, "No complete vanilla run matches"
