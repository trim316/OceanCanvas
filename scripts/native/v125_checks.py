"""Verify the public JAR, archived tests and continued validity of prior generation evidence."""
import hashlib
import json
import zipfile
from pathlib import Path
from candidate_verifier import verify_candidate

if not __debug__:
    raise RuntimeError("Assertions required")
release=Path("release/v1.25")
jar,digest=verify_candidate(release,"v253.125.79.0","b941c390c194fce46d9c40255d7e4f3f93154c5c","26.4.1")
previous=Path("release/v1.24")
with zipfile.ZipFile(next(previous.glob("*.jar"))) as a,zipfile.ZipFile(jar) as b:
    assert set(a.namelist())<=set(b.namelist())
    changed={k for k in b.namelist() if k not in a.namelist() or
        a.read(k).replace(b"v253.125.78.0",b"v253.125.79.0")!=b.read(k)}
    assert changed=={"net/oceancanvas/mod/gui/ProjectScreen.class"}|{
        "net/oceancanvas/v2/"+name+".class" for name in
        ("StoredHealth","StoredHealth$Palette","FeatureCatalog","LegacyRecords","Maintenance","Projects","Projects$Package","SavedAtlas")},changed
for line in (release/"JAR-SHA256.txt").read_text().splitlines():
    checksum,name=line.split("  ",1)
    file=release/name
    assert hashlib.sha256(file.read_bytes()).hexdigest()==checksum
    if file.suffix in (".args",".zip"):
        assert file.read_bytes()==(previous/name).read_bytes()
assert digest in (release/"Install-OceanCanvas.ps1").read_text()
report=json.loads(Path("release-evidence/v1.25/results.json").read_text())
for key in ("client","server","bundle","merge"):
    assert report[key]["jar"]==digest
    assert "BUILD SUCCESSFUL" in report[key]["events"][-1]
events=str(report["server"]["events"])
for event in ("Converted 9 stores","Saved search cancelled","Invalid saved preview",
              "Project changed. Start a new search.","Saved bookmarks 1"):
    assert event in events
for count in (2,1,0):
    assert f"examined=961 added={count} missing=0 invalid=0 failed=false" in events
assert "SAVED ATLAS UI PASS Saved bookmarks 2" in str(report["client"]["events"])
assert "BUNDLE PASS export" in str(report["bundle"]["events"])
assert "BUNDLE PASS merge and Ruby expansion" in str(report["merge"]["events"])
assert report["migration"]["originals"]==9 and report["migration"]["markersPreserved"]
assert report["transfer"]["frames"]==["Harbor","Start"] and report["transfer"]["photoRestored"]
with zipfile.ZipFile(jar) as z:
    hashes={k:hashlib.sha256(z.read(k)).hexdigest() for k in z.namelist()}
before=report["maximum"]["entries"]
assert set(before)==set(hashes)
assert {k for k in hashes if before[k]!=hashes[k]}=={
    "net/oceancanvas/v2/Projects.class","net/oceancanvas/v2/Projects$Package.class",
    "net/oceancanvas/mod/gui/ProjectScreen.class"}
import re
match=re.search(r"checked=(\d+) skipped=(\d+) issues=0 columns=(\d+) missing=0",str(report["maximum"]["events"]))
checked,skipped,columns=map(int,match.groups())
assert checked+skipped==1562500 and checked>0 and columns==checked*256
assert "BUILD SUCCESSFUL" in report["maximum"]["events"][-1]
print("V1.25 verified",digest)
