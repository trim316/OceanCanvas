"""Verify the public JAR, archived tests and continued validity of prior generation evidence."""
import hashlib
import json
import zipfile
from pathlib import Path
from candidate_verifier import verify_candidate

if not __debug__:
    raise RuntimeError("Assertions required")
release=Path("release/v1.24")
jar,digest=verify_candidate(release,"v253.125.78.0","8660743e9eed7e1727dbf5abba03a2b2e6e64846","26.4.1")
previous=Path("release/v1.23")
with zipfile.ZipFile(next(previous.glob("*.jar"))) as a,zipfile.ZipFile(jar) as b:
    assert set(a.namelist())<=set(b.namelist())
    changed={k for k in b.namelist() if k not in a.namelist() or
        a.read(k).replace(b"v253.125.77.0",b"v253.125.78.0")!=b.read(k)}
    assert changed=={"net/oceancanvas/mod/gui/NativeManagerScreen.class"}|{
        "net/oceancanvas/v2/"+name+".class" for name in
        ("StoredHealth","StoredHealth$Palette","WorldHealth","ManagerNetwork")},changed
for line in (release/"JAR-SHA256.txt").read_text().splitlines():
    checksum,name=line.split("  ",1)
    file=release/name
    assert hashlib.sha256(file.read_bytes()).hexdigest()==checksum
    if file.suffix in (".args",".zip"):
        assert file.read_bytes()==(previous/name).read_bytes()
assert digest in (release/"Install-OceanCanvas.ps1").read_text()
report=json.loads(Path("release-evidence/v1.24/results.json").read_text())
for key in ("client","small","large","area"):
    assert report[key]["jar"]==digest
    assert "BUILD SUCCESSFUL" in report[key]["events"][-1]
events=str(report["small"]["events"])
assert "Last stored survey chunk 0 0 - Unexpected terrain" in events
assert "Stored scan cancelled" in events
assert "checked=726 skipped=298 issues=0 columns=185856 missing=0" in events
assert "issues=1 columns=185600 missing=0 first=Floor chunk 0 0" in events
assert "STORED UI PASS 726 checked / 298 skip 185856 columns" in str(report["client"]["events"])
import re
area=re.search(r"STORED UI PASS (\d+) checked / (\d+) skip (\d+) columns",str(report["area"]["events"]))
passed,skip,coverage=map(int,area.groups())
assert passed+skip==256 and passed>0 and coverage==passed*256
match=re.search(r"checked=(\d+) skipped=(\d+) issues=0 columns=(\d+) missing=0",str(report["large"]["events"]))
checked,skipped,columns=map(int,match.groups())
assert checked+skipped==62500 and checked>0 and columns==checked*256
print("V1.24 verified",digest)
