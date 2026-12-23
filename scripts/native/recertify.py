"""Verify post-release observations against the published binary."""
from pathlib import Path
import hashlib
import json
import re
import sys

def verify(root, jar):
    if not __debug__:
        raise RuntimeError("Assertions required")
    digest = hashlib.sha256(jar.read_bytes()).hexdigest()
    assert digest == "03b8cd9380c6f1c5fbac1ba62e44181d1fa990cce609e5674fb43886e07da1a7"
    def read(name):
        return (root / (name+".txt")).read_text(encoding="utf8")
    elapsed, recorded = read("time").split()
    assert recorded == digest and 0 < float(elapsed) <= 28800
    for key in ("scale", "reopen", "guardian"):
        s = read(key)
        assert s.splitlines()[0] == digest and "BUILD SUCCESSFUL" in s
        assert "Loading Minecraft 26.4.1 with Fabric Loader 0.20.1" in s
    assert re.search(r"TICK_TEST_RESULT ticks=\d+ new_guardians=[1-9]\d*",read("guardian"))
    for label, dim, file in (("Studio","studio","studio"), ("canvas_ruby","canvas_ruby","ruby")):
        assert label+" RUNNING 0/1562500" in read("scale")
        for stage in ("scale","reopen"):
            assert label+" COMPLETE 1562500/1562500 queued=0" in read(stage)
        for point in ("0_0","-10000_-10000","9999_9999"):
            assert "WATER_"+point+"_"+dim in read("reopen")
        assert "PASS 1562500 FULL, lit, coordinates, ocean cells and 4 heightmaps; 0 masked chunks; 400000000 columns" in read(file)
    for token in (digest,"CUT_POWER","No space left on device","r.0.0.mca: OK","rolled back interrupted recovery","RESTORED_POWER"):
        assert token in read("power")
    assert read("exterior").splitlines()[0]=="candidate "+digest
    for x,z in [(125,0),(-126,0),(0,125),(0,-126),(128,128),(-128,-128),(125,124),(-126,-125)]:
        assert f"PASS {x} {z} blocks biomes heightmaps structures FULL lit" in read("exterior")
    runs = json.loads((root/"historical.json").read_text())
    assert len(runs) == 6
    for i, run in enumerate(runs):
        data = json.loads(run["record"].split("CURRENT_2K_SEGMENT_DONE ")[1])
        assert data["source"] == "b8d3184927400ef938dd187590792a4a0b8fe1f2"
        assert data["checkpoint"] == 410+i and data["chunks"] == 62500
        assert data["blocks"] == 4000
        assert data["phase"] == (["RESTORE"]*4+["FINAL","COMPLETE"])[i]
        assert data["current"] == [28241,37192,46085,54891,62500,1][i]
        assert data["total"] == (62500 if i < 5 else 1)
    assert data["overallApproxPercent"] == 100.0
    print("V1.21 follow-up evidence verified",digest)

if __name__=="__main__":
    verify(Path(sys.argv[1] if len(sys.argv)>1 else "release-evidence/v1.21/recertification"),
           Path("release/v1.21/oceancanvas-26.4.1-v253.125.75.0.jar"))
