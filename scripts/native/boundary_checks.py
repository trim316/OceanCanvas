from pathlib import Path
from zipfile import ZipFile
import csv
from candidate_verifier import verify_candidate

root = Path("release/v1.18")
jar, digest = verify_candidate(root, "v253.125.72.0", "d3523d75368ca4c75b9c9e260c91cd7de16308a1")
with ZipFile(jar) as z:
    assert "net/oceancanvas/v2/mixin/SculkPatchMixin.class" in z.namelist()
    assert b"SculkPatchMixin" in z.read("oceancanvas.native.mixins.json")
    assert not any("EdgeProbe" in name for name in z.namelist())
evidence = Path("release-evidence/v1.18")
log = (evidence / "runtime.txt").read_text(encoding="utf8")
for lab in ("edge", "both", "export", "import", "growth", "reopen"):
    assert lab + " " + digest in log
assert log.count("unsafe reads 14") == 2
assert log.count("SCULK LOCAL PASS") == 6
assert "Bounded sculk probe oceancanvas:canvas_ruby [4, 0] -> [2, 0]" in log
assert "Bounded sculk probe oceancanvas:canvas_ruby [2, 0] -> [0, 0]" in log
assert "unsafe reads 0" in log.split("edge "+digest)[1].split("both "+digest)[0]
for file in ("chunk_tickets.dat", "raids.dat"):
    assert "Could not save data to " + file in log
assert "BUNDLE PASS export" in log and "BUNDLE PASS merge and Ruby expansion" in log
assert "2 sheets" in log
assert "canvas_ruby COMPLETE 144/144 queued=0 bounds=-64 -64 128 128 retained=80" in log
assert "canvas_cove COMPLETE 400/400" in log
assert (evidence/"regression.txt").read_text().count("PASS 98304 blocks")==10
assert (evidence/"edge.txt").read_text().count("heightmaps equal True type changes 0")==6
seconds, final = (evidence/"time.txt").read_text().split()
assert "fix "+final in log and 0 < float(seconds) < 28800
with (evidence/"progress.csv").open() as f:
    rows = list(csv.DictReader(f))
for label, key, name in (("Studio", "studio", "studio"), ("canvas_ruby", "canvas_ruby", "ruby")):
    for session in {r["session"] for r in rows}:
        assert session+" unsafe reads 0" in log
    saved = [int(r["cursor"]) for r in rows if r["dimension"] == label and r["queued"] == "0"]
    assert saved == sorted(saved) and saved[0] == 0 and saved[-1] == 1562500
    assert log.count(label + " COMPLETE 1562500/1562500 queued=0") == 2
    for coord in ("0_0","-10000_-10000","9999_9999"):
        assert "WATER_" + coord + "_" + key in log
    audit = (evidence / (name + ".txt")).read_text()
    assert "PASS 1562500 FULL, lit, coordinates, ocean cells and 4 heightmaps" in audit
    assert "400000000 columns" in audit
print("V1.18 boundary, concurrent recovery and portability checks passed", digest)
