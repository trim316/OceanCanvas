from pathlib import Path
from candidate_verifier import verify_candidate
jar,digest=verify_candidate(Path("release/v1.9"),"v253.125.63.0","606ed8100dcb8f18bc0e90efadb5e27c630cbd10")
root=Path("release-evidence/v1.9")
log=(root/"runtime.txt").read_text()
for marker in ("oc19e "+digest,"Legacy stores migrated 2","Legacy stores already migrated","Catalog saved 1","No new starts","POLYGON PASS","LENS PASS","PLAN PASS"):
    assert marker in log,marker
assert log.count("Terrain transfer saved 4")==2
assert log.count("Stale transfer")==2
for name in ("forward","reverse"):
    audit=(root/(name+".txt")).read_text()
    assert audit.count("FULL lit")==5 and "TRANSFER PASS" in audit
print("V1.9 evidence matches",digest)
