from pathlib import Path
from candidate_verifier import verify_candidate
jar,digest=verify_candidate(Path("release/v1.11"),"v253.125.65.0","cfff18158babd4c58c75259c6c2c7923785836bd")
root=Path("release-evidence/v1.11")
log=(root/"runtime.txt").read_text()
assert log.count(digest)==8 and log.count("INTERRUPTED before commit")==3
for n in [1,2,5]:
    assert f"rolled back interrupted recovery {n} files" in log
for marker in ("Terrain transfer saved 25","Entities saved 1","Inventory saved 2","Converted 16 stores","Entity already loaded"):
    assert marker in log,marker
assert "TRANSACTION PASS" in (root/"audit.txt").read_text()
print("V1.11 evidence matches",digest)
