from pathlib import Path
from zipfile import ZipFile
import csv
from candidate_verifier import verify_candidate

root = Path("release/v1.17")
jar, digest = verify_candidate(root, "v253.125.71.0", "c768cfb388314f35142c19f0421616edde315b4c")
with ZipFile(jar) as z:
    assert "net/oceancanvas/mod/mixin/PaletteCacheMixin.class" in z.namelist()
    assert b"PaletteCacheMixin" in z.read("oceancanvas.mixins.json")
evidence = Path("release-evidence/v1.17")
seconds, measured = (evidence / "time.txt").read_text().split()
assert digest == measured and 0 < float(seconds) < 28800
log = (evidence / "runtime.txt").read_text(encoding="utf8")
for lab in ("ui", "after", "historical", "plans", "cert", "reopen"):
    assert lab + " " + digest in log
assert log.count("PLANES oceancanvas:canvas_ruby lines=1 tiles=1") == 2
for marker in ("PLANES oceancanvas:canvas_cove lines=1 tiles=0", "PLANES PASS",
               "Restored workspace links 1", "Phase Hull status=DONE complete=true",
               "Milestone Launch targetDate=March", "Blocker Missing ore complete=true",
               "Bookmark Port / Gate", "Plan migrated 1", "canvas_ruby Implemented plan",
               "canvas_cove Implemented plan"):
    assert marker in log, marker
with (evidence / "progress.csv").open() as f:
    rows = list(csv.DictReader(f))
for dimension, key, name in (("Studio", "studio", "studio"), ("canvas_ruby", "canvas_ruby", "ruby")):
    points = [int(row["cursor"]) for row in rows if row["dimension"] == dimension]
    assert points[0] == 0 and points[-1] == 1562500 and points == sorted(set(points))
    assert log.count(dimension + " COMPLETE 1562500/1562500 queued=0") == 2
    for coord in ("0_0","-10000_-10000","9999_9999"):
        assert "WATER_" + coord + "_" + key in log
    audit = (evidence / (name + ".txt")).read_text()
    assert "PASS 1562500 FULL, lit, coordinates, ocean cells and 4 heightmaps" in audit
    assert "400000000 columns" in audit
start = max(i for i,row in enumerate(rows) if row["cursor"] == "0")
end = next(i for i,row in enumerate(rows) if row["state"] == "COMPLETE")
assert len({row["dimension"] for row in rows[start+1:end]}) == 2
assert (evidence / "diagnostics.txt").read_text().count("PASS 98304 blocks") == 10
print("V1.17 concurrent generation, historical migration and Blueprint checks passed", digest)
