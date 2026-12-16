"""Check the exact planning release against V1.2."""
from pathlib import Path
import zipfile
from candidate_verifier import verify_candidate

if not __debug__:
    raise RuntimeError("Assertions required")
package = Path("release/v1.3")
evidence = Path("release-evidence/v1.3")
jar, sha = verify_candidate(package, "v253.125.57.0", "e07814719648c9fed2ba87515b83b18405d12731")
baseline = Path("release/v1.2/oceancanvas-26.2-v253.125.56.0.jar")
with zipfile.ZipFile(baseline) as old, zipfile.ZipFile(jar) as new:
    assert new.testzip() is None
    changed = {name for name in set(old.namelist()) | set(new.namelist())
               if name not in old.NameToInfo or name not in new.NameToInfo or
               old.read(name).replace(b"253.125.56.0", b"253.125.57.0") != new.read(name)}
    changed.discard("META-INF/MANIFEST.MF")
    classes = {Path(name).stem.split("$")[0] for name in changed}
    assert classes == {"ManagerNetwork", "NativeManagerScreen", "NativePlans",
                       "OceanCanvasBlueprintOverlay", "OceanCanvasZoneClientCache",
                       "PlanChannel", "PlanningScreen"}, changed

log = (evidence / "runtime.txt").read_text()
for marker in (sha, "OC native COMPLETE 1024/1024", "Operator and healthy storage required",
               "Stale plan. Reload before saving.", "PLAN PASS edit",
               "step=2 op=false paths=1 refs=1", "Local image linked", "PLAN PASS restart"):
    assert marker in log, marker
assert log.count("PLAN world lines=109 tiles=1") == 2
for screen in ("workspace", "study", "blueprint"):
    assert (evidence / (screen + ".png")).read_bytes().startswith(b"\x89PNG")
print("Planning release verified", sha)
