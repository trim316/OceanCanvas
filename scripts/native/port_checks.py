"""Collect installed-client evidence with a lab prefix or verify checked-in results."""
import hashlib
import json
import re
import shutil
import sys
from pathlib import Path
from zipfile import ZipFile
from candidate_verifier import verify_candidate

build = "v253.125.75.0"
jar, digest = verify_candidate(Path("release/v1.21"), build, "0697aab00c87ace905678bbe0a75fbdcd5472b8b", "26.4.1")
root = Path("release-evidence/v1.21")
labs = {"rates":"server","classic":"server","export":"client","import":"client","recover":"server","verify2":"server"}
def sha(file):
    return hashlib.sha256(file.read_bytes()).hexdigest()

if len(sys.argv)==2:
    root.mkdir(exist_ok=True, parents=True)
    base = sys.argv[1]
    for key, log in labs.items():
        lab = Path(base+key)
        assert sha(lab/"mods"/jar.name)==digest
        if log=="client":
            assert sha(lab/"client/mods"/jar.name)==digest
        data = (lab/(log+".log")).read_text(errors="replace")
        assert "BUILD SUCCESSFUL" in data and "RUNTIME-BUILD-IDENTITY build="+build in data
        assert "Detected unsafe terrain read" not in data and "Error loading saved data" not in data
        lines = [digest]+[s.rstrip() for s in data.splitlines() if re.search(
            r"ISOLATED_(?:ruby|cove)|RUBY_(?:CHANGED|RESTORED)|COVE_INTACT|protectedBy=Bay|Imported workspace 4|PLANES PASS|FORECAST PASS|BUNDLE PASS|WATER_-?\d|(?:Studio|canvas_ruby) (?:COMPLETE|expand )|BUILD SUCCESSFUL",s)]
        if key in ("rates",):
            lines.append((lab/"world/oceancanvas-native/canvas_ruby/rate-v1").read_text())
        lines=[re.sub(r" Confirm [a-f0-9-]+","",line) for line in lines]
        (root/(key+".txt")).write_text(chr(10).join(lines)+chr(10))
    client=Path(base+"import")
    book=json.loads((client/"world/oceancanvas-native/projects-v1.json").read_text())
    assert [f["event"] for f in book["history"]]==["Harbor","Start"]
    package,=(Path(base+"export")/"client/oceancanvas/packages").glob("*.oceanproject")
    with ZipFile(package) as archive:
        files=[archive.read(n) for n in archive.namelist() if n.endswith(".png")]
        photo,=(client/"client/oceancanvas/journal").rglob("*.png")
        image=client/"client/oceancanvas/imports/chart.png"
        assert sorted(files)==sorted([photo.read_bytes(),image.read_bytes()])
        (root/"timeline.json").write_text(json.dumps(dict(history=["Harbor","Start"],
            photo=sha(photo),image=sha(image),package=sha(package)),indent=2))
    lab=Path(base+"worldrestart")
    assert sha(lab/"mods"/jar.name)==digest
    log=(lab/"restart.log").read_text()
    assert "PREGEN-ACCEPTANCE-START" not in log and "OC halted" not in log
    saved=lab/"world/oceancanvas-native/creation.saved"
    lines=[digest,sha(saved),sha(lab/"restart.log")]
    lines.extend(line.rstrip() for line in log.splitlines() if re.search(
        r"nearest minecraft:|Stale selection|Region -20 -20|OC native COMPLETE|OC-(?:WATER|FLOOR|BIOME)-PASS|BUILD SUCCESSFUL",line))
    (root/"overworld.txt").write_text(chr(10).join(lines)+chr(10))
    for w in ("500","4000","5000","20000"):
        lab=Path(base+"fresh"+w)
        if (lab/"results/report.json").exists():
            assert sha(lab/"mods"/jar.name)==digest
            shutil.copytree(lab/"results",root/w,dirs_exist_ok=True)

for key, marker in dict(recover="RUBY_RESTORED",verify2="ISOLATED_ruby",classic="Imported workspace 4",rates="canvas_ruby expand",export="BUNDLE PASS export", **{"import":"BUNDLE PASS merge and Ruby expansion"}).items():
    data=(root/(key+".txt")).read_text()
    assert data.splitlines()[0]==digest and marker in data and "BUILD SUCCESSFUL" in data
assert "COVE_INTACT" in (root/"recover.txt").read_text()
assert "ISOLATED_cove" in (root/"verify2.txt").read_text()
timeline=json.loads((root/"timeline.json").read_text())
assert timeline["history"]==["Harbor","Start"] and timeline["photo"]==timeline["image"]
for w,n in ((500,1024),(4000,62500),(5000,98596),(20000,1562500)):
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
    if w==4000: assert report["elapsedThroughReceiptMs"]<600000
    print(w,report["elapsedThroughReceiptMs"],digest)

restart=(root/"overworld.txt").read_text()
assert restart.splitlines()[:2]==[digest,props["creationSha256"]]
for marker in ("nearest minecraft:monument is at","nearest minecraft:shipwreck is at","Region -20 -20 protected","Stale selection","Region -20 -20 unlocked","OC native COMPLETE 1562500/1562500 queued=0","OC-WATER-PASS","OC-FLOOR-PASS","OC-BIOME-PASS","BUILD SUCCESSFUL"):
    assert marker in restart
