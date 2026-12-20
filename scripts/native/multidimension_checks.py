from pathlib import Path
from zipfile import ZipFile
from candidate_verifier import verify_candidate

root = Path("release/v1.15")
jar, digest = verify_candidate(root, "v253.125.69.0", "c561d1d59f4c48da1e57aeddf0ef24c15a3ca580")
with ZipFile(jar) as z:
    for name in ("StudioCanvas", "CanvasPacks", "RegionProtection", "Projects$TaskInfo"):
        assert "net/oceancanvas/v2/" + name + ".class" in z.namelist()
pack = "OceanCanvas-Studio-26.2.zip"
assert (root / pack).read_bytes() == (Path("release/v1.14") / pack).read_bytes()
evidence = Path("release-evidence/v1.15")
log = (evidence / "runtime.txt").read_text(encoding="utf8")
for name in ("final", "reopen"):
    assert name + " " + digest in log
for marker in ("Restored workspace links 1", "Fit seals complete=true", "No missing workspace links",
               "canvas_ruby COMPLETE 64/64", "canvas_cove COMPLETE 400/400", "retained=144",
               "protectedBy=Bay quietBy=Bay", "inherited protection before unlocking",
               "ISOLATED_ruby", "ISOLATED_cove", "MULTI UI PASS Recovered 1",
               "RUBY_RESTORED", "COVE_INTACT", "Studio COMPLETE 1562500/1562500 queued=0",
               "WATER_0_0", "WATER_-10000_-10000", "WATER_9999_9999"):
    assert marker in log, marker
audit = (evidence / "audit.txt").read_text()
assert "PASS 1562500 FULL, lit, coordinates, ocean cells and 4 heightmaps" in audit
assert "400000000 columns" in audit
assert 0 < float((evidence / "seconds.txt").read_text()) < 28800
print("V1.15 named dimensions and maximum Studio evidence passed", digest)
