"""Compare an ordered 4000 canvas probe against a same-seed control with no OceanCanvas."""
from pathlib import Path
import sys, subprocess, shutil, io, zlib, struct, hashlib
import numpy as np
import nbtlib
src,root=map(lambda v:Path(v).resolve(),sys.argv[1:3])
runtime=Path("runtime-src").resolve()
points=[(125,0),(-126,0),(0,125),(0,-126),(128,128),(-128,-128),(125,124),(-126,-125)]
def generate(lab,active):
    (lab/"mods").mkdir(parents=True)
    for f in ("server.properties","eula.txt"): shutil.copy2(src/f,lab)
    for f in (src/"mods").glob("*.jar"):
        if active or f.name.startswith("fabric-api"):shutil.copy2(f,lab/"mods")
    shutil.copy2(root/"mods/guardian-test.jar",lab/"mods/exterior-test.jar")
    init=lab/"compare.gradle"
    config=(src/"harness.gradle").read_text().replace(src.as_posix(),lab.as_posix()).replace("5G","2G")
    init.write_text(config.replace("ActiveProcessorCount=10", "ActiveProcessorCount=2").replace("jvmArgs ", 'jvmArgs "-Dmax.bg.threads=1",'))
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
    generate(b,True)
def cells(tag,biome):
    palette=[str(v) if isinstance(v,str) else v.snbt() for v in tag["palette"]]
    if len(palette)==1:return np.full(4096,palette[0],dtype=object)
    bits=max(1 if biome else 4,(len(palette)-1).bit_length())
    shifts=np.arange(64//bits,dtype=np.uint64)*bits
    indices=((np.array(tag["data"],dtype=np.int64).view(np.uint64)[:,None]>>shifts)&((1<<bits)-1)).flatten()[:4096]
    return np.asarray(palette,dtype=object)[indices]
if not __debug__: raise RuntimeError("Assertions required")
jar,=(b/"mods").glob("oceancanvas*.jar")
assert not list((a/"mods").glob("oceancanvas*.jar"))
print("candidate",hashlib.sha256(jar.read_bytes()).hexdigest())
for lab in (a,b):
    log=(lab/"server.log").read_text()
    assert "ORDERED_DONE" in log and "BUILD SUCCESSFUL" in log
    assert "Detected unsafe terrain read" not in log
    assert "max.bg.threads=1" in (lab/"compare.gradle").read_text()
def settings(lab):
    return [s for s in (lab/"server.properties").read_text().splitlines() if not s.startswith("#")]
assert settings(a)==settings(b)
for x,z in points:
    u,v=read(a,x,z),read(b,x,z)
    assert u["status"]==v["status"]=="minecraft:full" and u["isLightOn"] and v["isLightOn"]
    for key in ("block_states","biomes"):
        sections=0
        for i,j in zip(u["sections"],v["sections"],strict=True):
            assert i["Y"]==j["Y"] and (key in i)==(key in j)
            if key not in i:continue
            l,r=cells(i[key],key=="biomes"),cells(j[key],key=="biomes")
            assert len(l)==len(r)==4096 and np.array_equal(l,r),(x,z,key,i["Y"])
            sections+=1
        assert sections==24
    assert u["Heightmaps"]==v["Heightmaps"] and u["structures"]==v["structures"],(x,z)
    print("PASS",x,z,"blocks biomes heightmaps structures FULL lit")
