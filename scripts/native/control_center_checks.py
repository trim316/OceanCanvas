"""Validate the V1.1 package, live-client evidence and scope of V1.0 evidence reuse."""
from pathlib import Path
import zipfile
from candidate_verifier import verify_candidate

if not __debug__:
    raise RuntimeError("Assertions required")
release = Path("release/v1.1")
source = (release / "candidate.properties").read_text().splitlines()[0].split("=")[1]
jar, sha = verify_candidate(release, "v253.125.55.0", source)
baseline = Path("release/26.2-v253.125.54.5/oceancanvas-26.2-v253.125.54.5.jar")
with zipfile.ZipFile(baseline) as old, zipfile.ZipFile(jar) as new:
    assert new.testzip() is None
    changed = {name for name in set(old.namelist()) | set(new.namelist())
               if name not in old.NameToInfo or name not in new.NameToInfo or
               old.read(name).replace(b"253.125.54.5", b"253.125.55.0") != new.read(name)}
    assert changed == {"net/oceancanvas/" + name + ".class" for name in (
        "mod/gui/NativeManagerScreen", "mod/gui/NativeManagerScreen$Hit", "mod/integration/OceanCanvasModMenuIntegration",
        "v2/ManagerNetwork", "v2/ManagerNetwork$Edit", "v2/RegionProtection")}, changed
proof = Path("release-evidence/v1.1/client.txt").read_text()
for marker in ("Operator required", "Stale selection", "grid=LLLL", "grid=LEEL",
               "Saved assign for 2 region(s)", "PROBE Mod Menu factory opened", "PROBE PASS",
               "PASS " + sha, "OC native COMPLETE 1024/1024"):
    assert marker in proof, marker
for case, marker in [("large","PROBE PASS large map 4000"), ("restart","PROBE PASS restart Harbor,,,Harbor EEEL")]:
    text = Path(f"release-evidence/v1.1/{case}.txt").read_text()
    assert marker in text and "PASS " + sha in text
print("Verified V1.1 client and package", sha)
