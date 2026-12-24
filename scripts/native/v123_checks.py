"""Verify the public JAR, archived tests and continued validity of prior generation evidence."""
import hashlib
import json
import zipfile
from pathlib import Path
from candidate_verifier import verify_candidate

if not __debug__:
    raise RuntimeError("Assertions required")
release=Path("release/v1.23")
jar,digest=verify_candidate(release,"v253.125.77.0","b5072fd301548da9940a02fb131ebe22d431c4b8","26.4.1")
previous=Path("release/v1.22")
with zipfile.ZipFile(next(previous.glob("*.jar"))) as a,zipfile.ZipFile(jar) as b:
    assert set(a.namelist())<=set(b.namelist())
    changed={k for k in b.namelist() if k not in a.namelist() or
        a.read(k).replace(b"v253.125.76.0",b"v253.125.77.0")!=b.read(k)}
    assert changed=={"net/oceancanvas/mod/gui/NativeManagerScreen.class"}|{
        "net/oceancanvas/v2/"+name+".class" for name in
        ("StoredHealth","StoredHealth$Read","StoredHealth$Palette","WorldHealth","WorldHealth$Ticket")},changed
for line in (release/"JAR-SHA256.txt").read_text().splitlines():
    checksum,name=line.split("  ",1)
    file=release/name
    assert hashlib.sha256(file.read_bytes()).hexdigest()==checksum
    if file.suffix in (".args",".zip"):
        assert file.read_bytes()==(previous/name).read_bytes()
assert digest in (release/"Install-OceanCanvas.ps1").read_text()
report=json.loads(Path("release-evidence/v1.23/results.json").read_text())
for key in ("client","small","large"):
    assert report[key]["jar"]==digest
    assert "BUILD SUCCESSFUL" in report[key]["events"][-1]
events=str(report["small"]["events"])
assert "Stored scan cancelled" in events
assert "checked=726 skipped=298 issues=0 columns=2904 missing=0" in events
assert "issues=1 columns=2900 missing=0 first=Floor chunk 0 0" in events
assert "STORED UI PASS 726 checked / 298 skip" in str(report["client"]["events"])
import re
match=re.search(r"checked=(\d+) skipped=(\d+) issues=0 columns=(\d+) missing=0",str(report["large"]["events"]))
checked,skipped,columns=map(int,match.groups())
assert checked+skipped==62500 and checked>0 and columns==checked*4
print("V1.23 verified",digest)
