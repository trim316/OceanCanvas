"""Check the exact expansion release against V1.4."""
from pathlib import Path
import zipfile
from candidate_verifier import verify_candidate

if not __debug__:
    raise RuntimeError("Assertions required")
package = Path("release/v1.5")
evidence = Path("release-evidence/v1.5")
jar, sha = verify_candidate(package, "v253.125.59.0", "f8b1969f070616fff8cb4e980d58e5cfa90d6039")
baseline = Path("release/v1.4/oceancanvas-26.2-v253.125.58.0.jar")
with zipfile.ZipFile(baseline) as old, zipfile.ZipFile(jar) as new:
    assert new.testzip() is None
    changed = {name for name in set(old.namelist()) | set(new.namelist())
               if name not in old.NameToInfo or name not in new.NameToInfo or
               old.read(name).replace(b"253.125.58.0", b"253.125.59.0") != new.read(name)}
    changed.discard("META-INF/MANIFEST.MF")
    classes = {name.split("$")[0].removesuffix(".class") for name in changed}
    expected = {"net/oceancanvas/v2/" + name for name in
                ["ManagerNetwork", "Projects", "Expansion", "RegionProtection", "WorldHealth",
                 "RegionJob", "NativeCanvas", "CanvasGeometry"]}
    assert classes == expected | {"net/oceancanvas/mod/gui/ProjectScreen"}, changed

import json
import hashlib

log = (evidence / "runtime.txt").read_text()
for marker in (sha, "Operator and healthy storage required", "forecast=320 192 256 1024",
               "GROW PASS edit", "GROW PASS restart", "GROW PASS fresh transfer",
               "OC expanded bounds -250 -250 640 250", "OC finished COMPLETE 320/320",
               "OC native COMPLETE 1344/1344", "OC finished COMPLETE 1024/1024",
               "PASS targets 320 heightmap columns 80000 preserved full rim 32 locked targets 0"):
    assert marker in log, marker
sample = (evidence / "example.oceanproject").read_bytes()
assert hashlib.sha256(sample).hexdigest() in log
package = json.loads(sample)
assert package["format"] == "OceanCanvas/1" and package["items"][1]["parent"] == 1
assert package["plans"]["paths"][0]["name"] == "Tideway"
assert len(package["plans"]["images"][0]["registrationPoints"]) == 2
print("Expansion and transfer verified", sha)
