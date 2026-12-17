from pathlib import Path
from candidate_verifier import verify_candidate
jar, digest = verify_candidate(Path("release/v1.8"),"v253.125.62.0","bb6401ff25f8fa7ae7cc4ba065b1ffbdb13759fc")
d=Path("release-evidence/v1.8")
log=(d/"runtime.txt").read_text()
for marker in (digest,"Plan migrated 1","Plan already current","Stale preview","Live canvas applied 1","LIVE_PASS","PERSIST_PASS","Cancelled later","health Scan complete","SCALE PASS","PLAN PASS"):
    assert marker in log,marker
assert log.count("OC finished COMPLETE 1024/1024")==4
assert "STRUCTURE PASS" in (d/"structures.txt").read_text()
assert (d/"scale.png").stat().st_size>1000
print("V1.8 evidence verified",digest)
