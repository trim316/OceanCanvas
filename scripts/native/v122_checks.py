"""Check release lineage, public assets, actual save observations and command results."""
import hashlib
import json
import re
import zipfile
from pathlib import Path
from candidate_verifier import verify_candidate

if not __debug__: raise RuntimeError("Assertions required")
release=Path("release/v1.22")
e=Path("release-evidence/v1.22")
jar,digest=verify_candidate(release,"v253.125.76.0","fac5747cd6b688d64263abbdec48fffc32907bc1","26.4.1")
prior=next(Path("release/v1.21").glob("*.jar"))
def sha(p):
    return hashlib.sha256(p.read_bytes()).hexdigest()

with zipfile.ZipFile(prior) as a,zipfile.ZipFile(jar) as b:
    assert set(a.namelist())<=set(b.namelist())
    diff={k for k in b.namelist() if k not in a.namelist() or a.read(k).replace(b"v253.125.75.0",b"v253.125.76.0")!=b.read(k)}
    assert diff=={"net/oceancanvas/v2/"+c+".class" for c in ("ManagerNetwork","WorldHealth","GenerationForecast")},diff
for size in (4000,20000):
    for profile in ("Parallel","Ordered"):
        args=(release/f"{profile}-{size}.args").read_text().splitlines()
        assert args==(["-Dmax.bg.threads=1"] if profile=="Ordered" else [])+[f"-Doceancanvas.newSize={size}","-Doceancanvas.profile=overnight","-Doceancanvas.vegetation=true"]
for line in (release/"JAR-SHA256.txt").read_text().splitlines():
    checksum, filename = line.split("  ",1)
    assert sha(release/filename)==checksum
assert digest in (release/"Install-OceanCanvas.ps1").read_text()
for size,total,limit in [(500,1024,600000),(4000,62500,600000),(20000,1562500,28800000)]:
    d=e/str(size)
    report=json.loads((d/"report.json").read_text())
    assert sha(d/"save-audit.txt")==report["auditSha256"]
    assert sha(d/"observations.zip")==report["observationsSha256"]
    with zipfile.ZipFile(d/"observations.zip") as archive:
        props=dict(s.split("=",1) for s in archive.read("generation.properties").decode("latin1").splitlines() if "=" in s and not s.startswith("#"))
    assert props==report["properties"]
    assert props["jarSha256"]==(sha(prior) if size==4000 else digest)
    assert int(props["verifiedFullAndLit"])==total and props["outstandingChunks"]==props["outstandingTickets"]=="0"
    assert report["telemetry"]["passed"] and report["telemetry"]["log_sha256"]==report["generationLogSha256"]
    assert report["telemetry"]["start_size_blocks"]==[size,size]
    assert 0<int(props["elapsedMillis"])<=report["elapsedThroughReceiptMs"]<limit
    assert f"PASS {total} FULL, lit" in (d/"save-audit.txt").read_text()
    assert f"{size*size} columns" in (d/"save-audit.txt").read_text()
    print(size,report["elapsedThroughReceiptMs"],props["jarSha256"])
forecast=(e/"forecast.txt").read_text()
assert "BG 1 " in forecast and "ETA sampling" in forecast and re.search(r"ETA [0-9]+-[0-9]+ min",forecast)
for file,expected,identity in [("ordered",1,sha(prior)),("partial",2,digest)]:
    data=(e/(file+".txt")).read_text()
    assert data.splitlines()[0]=="candidate "+identity
    assert f"Full eight-chunk matches {expected} of " in data
    assert len(re.findall(r"comparison [0-9]+ -?[0-9]+ -?[0-9]+ 0 blocks changed, heights equal True",data))>=8*expected
print("OceanCanvas V1.22 verified",digest)
