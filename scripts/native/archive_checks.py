"""Collect local Minecraft lab excerpts or verify the published evidence offline."""
from pathlib import Path
import hashlib
import re
import sys
from candidate_verifier import verify_candidate

jar, digest = verify_candidate(Path("release/v1.19"), "v253.125.73.0", "5b630c959c2c88e8c256286ebdc0ec325d2bbc78")
evidence = Path("release-evidence/v1.19")
labs = {"": "scale", "reopen": "reopen", "db": "server", "ref/client": "../client"}
if len(sys.argv) == 2:
    base = sys.argv[1]
    for suffix, log in labs.items():
        folder = Path(base + suffix)
        installed = (folder / "mods" / jar.name).read_bytes()
        assert hashlib.sha256(installed).hexdigest() == digest
        raw = (folder / (log + ".log")).read_text(errors="replace")
        assert "BUILD SUCCESSFUL" in raw and "RUNTIME-BUILD-IDENTITY build=v253.125.73.0" in raw
        assert not any(error in raw for error in (
            "Detected unsafe terrain read", "Error loading saved data", "Could not save data to",
            "Failed to load chunk", "Exception in server tick loop"))
        lines = [digest, "unsafe reads 0"]
        for line in raw.splitlines():
            if re.search(r"(Studio|canvas_ruby) (IDLE|RUNNING|COMPLETE) .*?/1562500|WATER_-?\d|REPAIR PASS|ClassicHarbor|FutureHarbor|Converted .*archive-v1|Bounded sculk probe|Saved the game|BUILD SUCCESSFUL",line):
                lines.append(line.rstrip())
        (evidence / (Path(log).name+".txt")).write_text(chr(10).join(lines)+chr(10))
    for name in ("time.txt", "studio.log", "ruby.log"):
        (evidence / (Path(name).stem+".txt")).write_text((Path(base)/name).read_text())

def read(name):
    return (evidence / (name+".txt")).read_text()

for log in labs.values():
    assert read(Path(log).name).startswith(digest + chr(10) + "unsafe reads 0")
assert "REPAIR PASS" in read("client")
for word in ("Converted 2 stores into archive-v1.jsonl","ClassicHarbor","FutureHarbor"):
    assert word in read("server")
seconds, installed = read("time").split()
assert installed == digest and 0 < float(seconds) < 28800
for label, dimension, audit in (("Studio","studio","studio"),("canvas_ruby","canvas_ruby","ruby")):
    assert label+" IDLE 0/1562500" in read("scale")
    cursors = [int(n) for n in re.findall(label+r" (?:RUNNING|COMPLETE) (\d+)/1562500 queued=0",read("scale"))]
    assert cursors == sorted(cursors) and cursors[0]==0 and cursors[-1]==1562500
    for log in ("scale","reopen"):
        assert label+" COMPLETE 1562500/1562500 queued=0" in read(log)
    for point in ("0_0","-10000_-10000","9999_9999"):
        assert "WATER_"+point+"_"+dimension in read("reopen")
    assert "PASS 1562500 FULL, lit, coordinates, ocean cells and 4 heightmaps" in read(audit)
    assert "400000000 columns" in read(audit)
print("V1.19 archive, reference repair and dual generation passed", digest, seconds)
