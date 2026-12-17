from pathlib import Path
from candidate_verifier import verify_candidate
jar,digest=verify_candidate(Path("release/v1.10"),"v253.125.64.0","463d446891142f2149a838929c99f169e4dc60f4")
root=Path("release-evidence/v1.10")
log=(root/"runtime.txt").read_text()
assert log.count(digest)==4
for marker in ("Include every structure","Include both chest halves","Stale transfer","Terrain transfer saved 2","minecraft:diamond","minecraft:emerald","Stale workspace","Imported workspace 6","Workspace already imported","APPLY SCALE PASS","CROSSING PASS","SUBTRACT PASS","INTERSECT PASS","PLAN PASS"):
    assert marker in log,marker
audit=(root/"audit.txt").read_text()
assert audit.count("seven diamonds")==2 and audit.count("priority 1 delay")==4 and "RECOVERY PASS" in audit
print("V1.10 evidence matches",digest)
