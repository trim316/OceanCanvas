"""Check the exact health release and compare its scope to V1.1."""
from pathlib import Path
import zipfile
from candidate_verifier import verify_candidate

if not __debug__:
    raise RuntimeError("Assertions required")
package = Path("release/v1.2")
evidence = Path("release-evidence/v1.2")
jar, sha = verify_candidate(package, "v253.125.56.0", "cc16ebe2a17449d22b64c24035e07626ba38e995")
baseline = Path("release/v1.1/oceancanvas-26.2-v253.125.55.0.jar")
with zipfile.ZipFile(baseline) as old, zipfile.ZipFile(jar) as new:
    assert new.testzip() is None
    changed = {name for name in set(old.namelist()) | set(new.namelist())
               if name not in old.NameToInfo or name not in new.NameToInfo or
               old.read(name).replace(b"253.125.55.0", b"253.125.56.0") != new.read(name)}
    assert changed == {"net/oceancanvas/" + name + ".class" for name in (
        "mod/gui/NativeManagerScreen", "v2/ManagerNetwork", "v2/ManagerNetwork$Edit",
        "v2/NativeCanvas", "v2/StructureRepair", "v2/RegionProtection",
        "v2/WorldHealth", "v2/WorldHealth$Ticket")}, changed
proof = (evidence / "runtime.txt").read_text()
for marker in ("HEALTH injected", "Floor XZ 0 0", "Missing seals 1", "Seals fixed 1",
               "Fill 1 keep 1", "repaired minecraft:monument blocks=1 chests=0 preserved=1",
               "0 flagged||Missing seals 0|[1, 0]", "READ ONLY", "HEALTH client PASS",
               "HEALTH restart PASS repaired=Block{minecraft:sea_lantern}", "PROBE PASS", "PASS " + sha):
    assert marker in proof, marker
assert "columns=20736 flagged=1" in (evidence / "diagnostics.txt").read_text()
assert "PASS 1024 FULL, lit" in (evidence / "save-audit.txt").read_text()
fresh = (evidence / "generation.txt").read_text()
assert "build=v253.125.56.0" in fresh and "COMPLETE 1024/1024 queued=0" in fresh and sha in fresh
print("Verified health and recovery release", sha)
