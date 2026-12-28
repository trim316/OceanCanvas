"""Verify the public JAR, archived tests and continued validity of prior generation evidence."""
import hashlib
import json
import zipfile
from pathlib import Path
from candidate_verifier import verify_candidate

if not __debug__:
    raise RuntimeError("Assertions required")
release=Path("release/v1.26")
jar,digest=verify_candidate(release,"v253.125.80.0","65dd8c702b33a5648559e9a454bd22542169699b","26.4.1")
previous=Path("release/v1.25")
with zipfile.ZipFile(next(previous.glob("*.jar"))) as a,zipfile.ZipFile(jar) as b:
    assert set(a.namelist())<=set(b.namelist())
    changed={k for k in b.namelist() if k not in a.namelist() or
        a.read(k).replace(b"v253.125.79.0",b"v253.125.80.0")!=b.read(k)}
    assert changed=={
        "net/oceancanvas/mod/gui/NativeManagerScreen.class",
        "net/oceancanvas/mod/gui/NativeManagerScreen$Hit.class",
        "net/oceancanvas/v2/LegacySafeguards.class",
        "net/oceancanvas/v2/ManagerNetwork.class",
        "net/oceancanvas/v2/Maintenance.class",
    },changed
for line in (release/"JAR-SHA256.txt").read_text().splitlines():
    checksum,name=line.split("  ",1)
    file=release/name
    assert hashlib.sha256(file.read_bytes()).hexdigest()==checksum
    if file.suffix in (".args",".zip"):
        assert file.read_bytes()==(previous/name).read_bytes()
assert digest in (release/"Install-OceanCanvas.ps1").read_text()
report=json.loads(Path("release-evidence/v1.26/results.json").read_text())
for key in ("client","server","restart"):
    assert report[key]["jar"]==digest
    assert "BUILD SUCCESSFUL" in report[key]["events"][-1]
events=str(report["server"]["events"])
for event in ("Add 3 whole 512x512 locks","Region X Z 1/1 [-1 -1, -1 0, 0 -1]",
              "Stale safeguards preview","Invalid zones","Added 3 historical region locks",
              "No additional region locks"):
    assert event in events
assert "No additional region locks" in str(report["restart"]["events"])
assert "GUARDS UI PASS LLEE" in str(report["client"]["events"])
assert report["client"]["locks"]==["-1 -1","0 -1"]
assert report["server"]["locks"]==["-1 -1","-1 0","0 -1"]
print("V1.26 verified",digest)
