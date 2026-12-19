from pathlib import Path
from zipfile import ZipFile
from candidate_verifier import verify_candidate

root=Path("release/v1.14")
jar,digest=verify_candidate(root,"v253.125.68.0","2772fff67950099e38633ffdcdf1882559274d94")
with ZipFile(jar) as z:
    assert "net/oceancanvas/v2/StudioCanvas.class" in z.namelist()
pack="OceanCanvas-Studio-26.2.zip"
assert (root/pack).read_bytes()==(Path("release/v1.13")/pack).read_bytes()
evidence=Path("release-evidence/v1.14")
log=(evidence/"runtime.txt").read_text()
for name in ("h","i","atlas2"):
    assert name+" "+digest in log
for marker in ("Studio PAUSED","Studio COMPLETE 3136/3136","STUDIO UI PASS","EXPANDED_WATER",
               "Entity already loaded","STUDIO_PIG","NO_OVERWORLD_PIG","INTERRUPTED before commit",
               "rolled back interrupted recovery 3 files","Studio Terrain transfer saved 1",
               "RECOVERED_STUDIO","OVERWORLD_INTACT","Catalog saved 1","No new Atlas entries"):
    assert marker in log,marker
for kind in ("entities","poi","region"):
    assert "dimensions/oceancanvas/studio/"+kind+"/r.0.0.mca" in log
audit=(evidence/"audit.txt").read_text()
assert "1834 full chunks 1046 retained 256 locked 0 dark samples" in audit
assert "lighting and 4 heightmaps" in audit
print("V1.14 Studio checks passed",digest)
