"""Verify the published client, retained scale receipts and offline audit evidence."""
from pathlib import Path
import hashlib
import json
import uuid
import zipfile
from candidate_verifier import verify_candidate

if not __debug__:
    raise RuntimeError("Assertions required")
root = Path("release-evidence/v1.6")
jar, sha = verify_candidate(Path("release/v1.6"), "v253.125.60.0", "f9ce775ed2b92578e11158a4650cf55fb386af1c")
report = (root / "runtime.txt").read_text()
audit = (root / "audit.txt").read_text()
stats = dict(line.split("=", 1) for line in (root / "generation.properties").read_text().splitlines()
             if line and not line.startswith("#"))
receipt = (root / "creation.saved").read_bytes()
assert receipt == (root / "creation.intent").read_bytes()
assert hashlib.sha256(receipt).hexdigest() == stats["creationSha256"]
identity = str(uuid.UUID(bytes=receipt[4:20]))
assert identity == stats["worldUuid"] and report.count(identity) == 2
assert stats["jarSha256"] in report and sha in report
assert int(stats["elapsedMillis"]) < 8 * 3600 * 1000
assert stats["outstandingChunks"] == stats["outstandingTickets"] == "0"
assert stats["widthBlocks"] == "20000" and stats["verifiedFullAndLit"] == "1557868"
mask = (root / "targets.bin").read_bytes()
assert sum(b.bit_count() for b in mask) == 1557868
assert hashlib.sha256(mask).hexdigest() in audit
assert "PASS 1557868 FULL, lit, coordinates, ocean cells and 4 heightmaps" in audit
assert "397619885 structure or obstructed columns excluded 1194323" in audit
assert report.count("OC native COMPLETE 1559212/1559212") == 2
for marker in ["OC progress RUNNING 5120/", "BUILD FAILED", "OC finished COMPLETE 1557868/1557868",
               "PASS eligibility", "JOURNAL PASS", "WARP PASS", "GROW PASS scoped health and terrain",
               "GROW PASS image transfer", "PASS persisted 51 paths"]:
    assert marker in report, marker
scale = json.loads((root / "scale-classes.json").read_text())
with zipfile.ZipFile(jar) as z:
    assert z.testzip() is None
    assert all("net/oceancanvas/v2/"+name+".class" in scale for name in
               ("Expansion", "NativeCanvas", "Admission", "operation/CanvasCreationCheckpoint"))
    different = {Path(n).stem.split("$")[0] for n, digest in scale.items()
                 if n not in z.NameToInfo or hashlib.sha256(z.read(n)).hexdigest() != digest}
    assert different <= {"ManagerNetwork", "Projects", "PlanChannel", "RegionProtection", "WorldHealth"}, different
print("Scale recovery, client checks and release package verified", sha)
