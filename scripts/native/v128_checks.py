"""Verify the public JAR, archived tests and continued validity of prior generation evidence."""
import hashlib
import json
import zipfile
from pathlib import Path
from candidate_verifier import verify_candidate

if not __debug__:
    raise RuntimeError("Assertions required")
release=Path("release/v1.28")
jar,digest=verify_candidate(release,"v253.125.82.0","df0b3c6801698465c53df7f3a0498c8a14396a62","26.4.1")
previous=Path("release/v1.27")
with zipfile.ZipFile(next(previous.glob("*.jar"))) as a,zipfile.ZipFile(jar) as b:
    assert set(a.namelist())<=set(b.namelist())
    changed={k for k in b.namelist() if k not in a.namelist() or
        a.read(k).replace(b"v253.125.81.0",b"v253.125.82.0")!=b.read(k)}
    assert changed=={'net/oceancanvas/v2/Expansion.class', 'net/oceancanvas/v2/TerrainTransfer.class', 'net/oceancanvas/v2/Maintenance.class', 'net/oceancanvas/mod/gui/NativeManagerScreen.class', 'net/oceancanvas/v2/LegacySafeguards.class', 'net/oceancanvas/v2/ManagerNetwork.class', 'net/oceancanvas/v2/NativeCanvas.class', 'net/oceancanvas/v2/RegionProtection.class', 'net/oceancanvas/v2/StoredHealth$Palette.class', 'net/oceancanvas/v2/SurveyCheckpoint.class', 'net/oceancanvas/v2/RegionJob.class', 'net/oceancanvas/mod/gui/NativeManagerScreen$Hit.class', 'net/oceancanvas/v2/StoredHealth.class', 'net/oceancanvas/v2/ChunkJob.class', 'net/oceancanvas/v2/ChunkFootprint.class', 'net/oceancanvas/v2/ChunkLocks.class', 'net/oceancanvas/v2/StructureRepair.class', 'net/oceancanvas/v2/WorldHealth.class'},changed
for line in (release/"JAR-SHA256.txt").read_text().splitlines():
    checksum,name=line.split("  ",1)
    file=release/name
    assert hashlib.sha256(file.read_bytes()).hexdigest()==checksum
    if file.suffix in (".args",".zip"):
        assert file.read_bytes()==(previous/name).read_bytes()
assert digest in (release/"Install-OceanCanvas.ps1").read_text()
report=json.loads(Path("release-evidence/v1.28/results.json").read_text())
for item in report.values():
    assert item["jar"]==digest
    assert "BUILD SUCCESSFUL" in item["events"][-1]
def events(key):
    return "\n".join(report[key]["events"])
assert "GUARDS UI PASS PPEE" in events("client")
assert "Added 20 historical chunk locks" in events("locks")
assert "Stale chunk protection preview" in events("locks")
assert "Chunk 1 1 not proposed" in events("locks")
assert "No additional chunk locks" in events("reload")
assert "OC survey checkpoint 323/1024" in events("queue")
assert "OC survey resumed 323/1024" in events("resume")
assert "checked=726 skipped=298 issues=0 missing=0 columns=185856" in events("readback")
import re
for key,total,limit in (("four",62500,600000),("maximum",1562500,28800000)):
    log=events(key)
    finish=re.search(f"OC finished COMPLETE {total}/{total} .*elapsedMs=([0-9]+)",log)
    assert 0<int(finish[1])<limit
    result=re.search(r"OC deep report overnight .*checked=(\d+) skipped=(\d+) issues=0 missing=0 columns=(\d+)",log)
    assert result.start()>finish.end()
    checked,skipped,columns=map(int,result.groups())
    assert checked+skipped==total and columns==checked*256
print("V1.28 verified",digest)
