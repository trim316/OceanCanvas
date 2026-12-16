from pathlib import Path
from candidate_verifier import verify_candidate
jar, digest = verify_candidate(Path("release/v1.7"),"v253.125.61.0","a837d06adcc8a5f045e1425788288607394974cf")
d=Path("release-evidence/v1.7")
log=(d/"runtime.txt").read_text()
assert log.count("PASS "+digest)==3
for marker in ("COMPLETE 1024/1024","COMPLETE 6/6","COMPLETE 4/4","Protected or outside","Stale confirmation","SOLID faces=10","PLAN PASS","CHAIN PASS"):
    assert marker in log, marker
assert "AUDIT PASS" in (d/"audit.txt").read_text()
assert (d/"solid.png").stat().st_size>1000
print("V1.7 evidence matches",digest)
