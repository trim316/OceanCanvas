"""Preview-only regression with the recovery Creative 4000 ZIP and Java 25."""
from pathlib import Path
import hashlib
import subprocess
import tempfile
import sys

jar, world = map(Path, sys.argv[1:])
with world.open("rb") as stream:
    if hashlib.file_digest(stream, "sha256").hexdigest() != "ab54e001d66e687144b56f2a45948d88638cdb59a68425625c7a5dd25273825a":
        raise ValueError("Use the original OceanCanvas-Creative-4000.zip")

with tempfile.TemporaryDirectory() as tmp:
    dest = Path(tmp) / "unwritten"
    for mode in ("vanilla", "rewipe"):
        for x, z in [(-2, -2), (-1, -2), (1, 1)]:
            command = ["java", "-cp", jar, "net.oceancanvas.v2.RegionJob",
                       mode, world, dest, str(x), str(z)]
            p = subprocess.run(command, capture_output=True, text=True, timeout=90)
            if x < 0:
                assert p.returncode and "shipwreck start chunk -33,-37" in p.stderr, p.stderr
            else:
                assert not p.returncode and "Append REPLACE-" in p.stdout, p.stderr
            assert not list(Path(tmp).iterdir())
            print("PASS", mode, x, z)
