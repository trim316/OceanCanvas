"""Check the exact project release against V1.3."""
from pathlib import Path
import zipfile
from candidate_verifier import verify_candidate

if not __debug__:
    raise RuntimeError("Assertions required")
package = Path("release/v1.4")
evidence = Path("release-evidence/v1.4")
jar, sha = verify_candidate(package, "v253.125.58.0", "9b3f10625ce79f9c035b854eab8225e56314537c")
baseline = Path("release/v1.3/oceancanvas-26.2-v253.125.57.0.jar")
with zipfile.ZipFile(baseline) as old, zipfile.ZipFile(jar) as new:
    assert new.testzip() is None
    changed = {name for name in set(old.namelist()) | set(new.namelist())
               if name not in old.NameToInfo or name not in new.NameToInfo or
               old.read(name).replace(b"253.125.57.0", b"253.125.58.0") != new.read(name)}
    changed.discard("META-INF/MANIFEST.MF")
    classes = {name.split("$")[0].removesuffix(".class") for name in changed}
    assert classes == {"net/oceancanvas/v2/ManagerNetwork", "net/oceancanvas/v2/Projects",
                       "net/oceancanvas/mod/gui/NativeManagerScreen",
                       "net/oceancanvas/mod/gui/ProjectScreen"}, changed

import json
import xml.etree.ElementTree as ET

log = (evidence / "runtime.txt").read_text()
for marker in (sha, "Operator and healthy storage required", "Stale project. Reload first.",
               "items=1 revision=5 Saved", "items=2 revision=6 Saved", "PROJECT PASS edit",
               "op=false items=2 revision=6 Viewer", "PROJECT PASS restart"):
    assert marker in log, marker
data = json.loads((evidence / "projects.json").read_text())
assert data["active"] == 1 and data["items"][1]["parent"] == 1
svg = ET.parse(evidence / "atlas.svg")
assert len(svg.findall(".//{*}circle")) == 2
assert [t.text for t in svg.findall(".//{*}text") if t.text] == ["Harbor & Coast", "Build pier"]
for screen in ("projects", "timeline", "atlas"):
    assert (evidence / (screen + ".png")).read_bytes().startswith(b"\x89PNG")
print("Project release verified", sha)
