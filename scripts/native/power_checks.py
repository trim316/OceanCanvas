from pathlib import Path
from candidate_verifier import verify_candidate
from zipfile import ZipFile

jar,digest=verify_candidate(Path("release/v1.12"),"v253.125.66.0","e05c5d6a2daa6be556d993a6bef3628c0c471bed")
evidence=Path("release-evidence/v1.12")
local=(evidence/"runtime.txt").read_text()
assert digest in local
assert local.count("rolled back interrupted recovery 5 files")==3
assert local.count("Armed retained and region unchanged")==2
assert local.count("Terrain transfer saved 25")==2
for key in ("INTERRUPTED before commit","No intact recovery copy","AccessDenied",
            "Convert 16 stores, 41 records","Saved records edition 1",
            "Stale records edition","Saved records edition 2","16 original files byte-identical"):
    assert key in local,key
with ZipFile(jar) as archive:
    for name in ("LegacyRecords","LegacyEditor","RecoveryTransaction"):
        assert "net/oceancanvas/v2/"+name+".class" in archive.namelist()
print("V1.12 local evidence matches",digest)

guest=(evidence/"guest.txt").read_text()
assert digest in guest
for marker in ("INTERRUPTED before commit","CUT_POWER","FileSystemException","No space left on device",
               "r.0.0.mca: OK","rolled back interrupted recovery 5 files","RESTORED_POWER"):
    assert marker in guest,marker
print("Guest recovery evidence matches",digest)
