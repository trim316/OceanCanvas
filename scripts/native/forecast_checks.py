"""Collect installed-client evidence with a lab prefix or verify checked-in results."""
import hashlib
import json
import re
import shutil
import sys
from pathlib import Path
from zipfile import ZipFile
from candidate_verifier import verify_candidate

build = "v253.125.74.0"
jar, digest = verify_candidate(Path("release/v1.20"), build, "b31ab657363030474a33bb738e42bf7e7662bc84")
root = Path("release-evidence/v1.20")
labs = {"rates": "server", "restart": "server", "gui": "client", "reopen": "reopen"}
def sha(file):
    return hashlib.sha256(file.read_bytes()).hexdigest()

if len(sys.argv)==2:
    base = sys.argv[1]
    for key, log in labs.items():
        lab = Path(base+key)
        assert sha(lab/"mods"/jar.name)==digest
        if key=="gui":
            assert sha(lab/"client/mods"/jar.name)==digest
        data = (lab/(log+".log")).read_text(errors="replace")
        assert "BUILD SUCCESSFUL" in data and "RUNTIME-BUILD-IDENTITY build="+build in data
        assert "Detected unsafe terrain read" not in data and "Error loading saved data" not in data
        lines = [digest]+[s.rstrip() for s in data.splitlines() if re.search(
            r"FORECAST PASS|BUNDLE PASS|WATER_-?\d|(?:Studio|canvas_ruby) (?:COMPLETE|expand )|BUILD SUCCESSFUL",s)]
        if key in ("rates","restart"):
            lines.append((lab/"world/oceancanvas-native/canvas_ruby/rate-v1").read_text())
        (root/(key+".txt")).write_text(chr(10).join(lines)+chr(10))
    lab=Path(base+"worldrestart")
    assert sha(lab/"mods"/jar.name)==digest
    log=(lab/"restart.log").read_text()
    assert "PREGEN-ACCEPTANCE-START" not in log and "OC halted" not in log
    saved=lab/"world/oceancanvas-native/creation.saved"
    lines=[digest,sha(saved),sha(lab/"restart.log")]
    lines.extend(line.rstrip() for line in log.splitlines() if re.search(
        r"OC native COMPLETE|OC-(?:WATER|FLOOR|BIOME)-PASS|BUILD SUCCESSFUL",line))
    (root/"overworld.txt").write_text(chr(10).join(lines)+chr(10))
    for w in ("500","5000","20000"):
        lab=Path(base+"fresh"+w)
        if (lab/"results/report.json").exists():
            assert sha(lab/"mods"/jar.name)==digest
            shutil.copytree(lab/"results",root/w,dirs_exist_ok=True)

logs={k:(root/(k+".txt")).read_text() for k in labs}
assert all(s.startswith(digest) and "BUILD SUCCESSFUL" in s for s in logs.values())
for key in ("rates","restart"):
    dim, count, ns = logs[key].splitlines()[-1].split()
    assert dim=="oceancanvas:canvas_ruby" and count=="64"
    speed=max(1,64000000000//int(ns))
    assert f"rate={speed} chunks/s estimate={(176+speed-1)//speed}s" in logs[key]
assert logs["rates"].splitlines()[-1]==logs["restart"].splitlines()[-1]
assert re.search(r"FORECAST PASS 0 80 0 64 [0-9]+ "+str(speed)+r"\b",logs["gui"])
assert "BUNDLE PASS merge and Ruby expansion" in logs["gui"]
for label,dim in (("Studio","studio"),("canvas_ruby","canvas_ruby")):
    assert label+" COMPLETE 1562500/1562500 queued=0" in logs["reopen"]
    for point in ("0_0","-10000_-10000","9999_9999"):
        assert "WATER_"+point+"_"+dim in logs["reopen"]
for w,n in ((500,1024),(5000,98596),(20000,1562500)):
    folder=root/str(w)
    report=json.loads((folder/"report.json").read_text())
    bundle=folder/"observations.zip"
    audit=folder/"save-audit.txt"
    assert sha(bundle)==report["observationsSha256"] and sha(audit)==report["auditSha256"]
    with ZipFile(bundle) as z:
        props=dict(line.split("=",1) for line in z.read("generation.properties").decode("latin1").splitlines()
                   if "=" in line and not line.startswith("#"))
    assert props==report["properties"] and props["build"]==build and props["jarSha256"]==digest
    t=report["telemetry"]
    assert t["passed"] and t["world_uuid"]==props["worldUuid"] and t["log_sha256"]==report["generationLogSha256"]
    assert t["start_size_blocks"]==[w,w] and t["authoritative_completion_chunks"]==int(props["verifiedFullAndLit"])==n
    assert props["outstandingChunks"]==props["outstandingTickets"]=="0"
    assert f"PASS {n} FULL, lit" in audit.read_text()
    assert 0<int(props["elapsedMillis"])<=report["elapsedThroughReceiptMs"]<=28800000
    print(w,report["elapsedThroughReceiptMs"],digest)

restart=(root/"overworld.txt").read_text()
assert restart.splitlines()[:2]==[digest,props["creationSha256"]]
for marker in ("OC native COMPLETE 1562500/1562500 queued=0","OC-WATER-PASS","OC-FLOOR-PASS","OC-BIOME-PASS","BUILD SUCCESSFUL"):
    assert marker in restart
