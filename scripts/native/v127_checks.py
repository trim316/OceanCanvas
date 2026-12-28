"""Verify the public JAR, archived tests and continued validity of prior generation evidence."""
import hashlib
import json
import zipfile
from pathlib import Path
from candidate_verifier import verify_candidate

if not __debug__:
    raise RuntimeError("Assertions required")
release=Path("release/v1.27")
jar,digest=verify_candidate(release,"v253.125.81.0","d92566a80168c98e22b6be9e43f2bfbbcf42bcf4","26.4.1")
previous=Path("release/v1.26")
with zipfile.ZipFile(next(previous.glob("*.jar"))) as a,zipfile.ZipFile(jar) as b:
    assert set(a.namelist())<=set(b.namelist())
    changed={k for k in b.namelist() if k not in a.namelist() or
        a.read(k).replace(b"v253.125.80.0",b"v253.125.81.0")!=b.read(k)}
    assert changed=={
        "net/oceancanvas/mod/gui/NativeManagerScreen.class",
        "net/oceancanvas/v2/WorldHealth.class",
        "net/oceancanvas/v2/WorldHealth$Ticket.class",
        "net/oceancanvas/v2/Maintenance.class",
    },changed
for line in (release/"JAR-SHA256.txt").read_text().splitlines():
    checksum,name=line.split("  ",1)
    file=release/name
    assert hashlib.sha256(file.read_bytes()).hexdigest()==checksum
    if file.suffix in (".args",".zip"):
        assert file.read_bytes()==(previous/name).read_bytes()
assert digest in (release/"Install-OceanCanvas.ps1").read_text()
report=json.loads(Path("release-evidence/v1.27/results.json").read_text())
expected="Stored complete checked=726 skipped=298 issues=0 missing=0 columns=185856"
for key in ("client","queue","resume","readback","fresh","recurring"):
    assert report[key]["jar"]==digest
    assert "BUILD SUCCESSFUL" in report[key]["events"][-1]
    if key!="queue":
        assert expected in str(report[key]["events"])
fresh=str(report["fresh"]["events"])
assert fresh.index("Overnight waiting")<fresh.index("Overnight cancelled")<fresh.index("OC finished COMPLETE 1024/1024")<fresh.index("OC deep report overnight")
assert "Overnight already queued" in str(report["queue"]["events"])
assert "Scheduled scan active" in str(report["queue"]["events"])
assert "OVERNIGHT UI PASS" in str(report["client"]["events"])
assert "Cancelled dailyCheck" in str(report["recurring"]["events"])
assert "OC deep report" not in str(report["readback"]["events"])
assert report["resume"]["report"] in str(report["readback"]["events"])
print("V1.27 verified",digest)
