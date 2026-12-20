from pathlib import Path
import json
from candidate_verifier import verify_candidate

root = Path("release/v1.16")
jar, digest = verify_candidate(root, "v253.125.70.0", "cdf531c5ac5c9907d600b70aeba3681482fb0ee5")
evidence = Path("release-evidence/v1.16")
runtime = (evidence / "runtime.txt").read_text()
for lab in ("e", "d", "verified"):
    assert lab + " " + digest in runtime
assert runtime.count("Catalog saved 2") == 2
assert runtime.count("No new Atlas entries") == 4
assert "Server / Region change oceancanvas:canvas_ruby EEEL" in runtime
assert "ATLAS UI PASS oceancanvas:canvas_ruby" in runtime
frame = json.loads((evidence / "projects.json").read_text())
assert frame["dimension"] == "oceancanvas:canvas_ruby"
assert frame["items"][1]["info"]["parentTask"] == 1
for name in ("ruby", "cove"):
    notes = [i["note"] for i in frame["items"] if i.get("dimension") == "oceancanvas:canvas_" + name]
    assert len(notes) == 2 and any(n.startswith("Shoreline") for n in notes)
assert (evidence / "atlas.svg").read_text().count("<circle ") == 2
assert frame["dimension"] in (evidence / "index.html").read_text()
print("V1.16 Atlas and Timeline checks passed", digest)
