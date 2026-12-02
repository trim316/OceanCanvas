"""Run the V2 Fabric live fixture in fresh local directories."""
import argparse
import os
from pathlib import Path
import subprocess
import tempfile
import time


def run(gradle, runtime, directory, size, phase, seed):
    if phase != "reopen":
        directory.mkdir()
        (directory / ".oceancanvas-disposable").write_text("OceanCanvas V2\n")
        (directory / "eula.txt").write_text("eula=true\n")
        (directory / "server.properties").write_text(
            f"level-name=fixture-world\nlevel-seed={seed}\ngenerate-structures=false\n"
            "server-ip=127.0.0.1\nserver-port=0\nonline-mode=false\n"
            "view-distance=2\nsimulation-distance=2\nspawn-animals=false\nspawn-monsters=false\n"
        )
    start = time.monotonic()
    log = directory / f"{phase}.log"
    with log.open("wb") as output:
        subprocess.run(
            [str(gradle), "--offline", "--no-daemon", "runLiveOcean",
             f"-PliveOceanDir={directory.as_posix()}", f"-PliveOceanSize={size}",
             f"-PliveOceanPhase={phase}"],
            cwd=runtime, stdout=output, stderr=subprocess.STDOUT, check=True, timeout=240,
        )
    result_file = directory / f"{phase}.result"
    if not result_file.is_file():
        raise SystemExit(f"Server exited without a {phase} result. See {log}")
    result = dict(line.split("=", 1) for line in result_file.read_text().splitlines())
    print(f"{size * size} chunks, seed {seed}, {phase}: "
          f"request {result['chunkRequestMillis']} ms, flush {result['flushMillis']} ms, "
          f"wall {time.monotonic() - start:.1f} s, installed {result['installed']}", flush=True)
    return result


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--sides", nargs="+", type=int, choices=[1, 4, 16], default=[1, 4, 16])
    parser.add_argument("--seed", type=int, default=261202)
    parser.add_argument("--gradle", type=Path)
    args = parser.parse_args()
    runtime = Path(__file__).resolve().parents[1]
    gradle = args.gradle.resolve() if args.gradle else runtime / ("gradlew.bat" if os.name == "nt" else "gradlew")
    root = Path(tempfile.mkdtemp(prefix="oceancanvas-v2-")).resolve()
    print(f"Disposable fixture directory: {root}", flush=True)
    for size in args.sides:
        baseline = run(gradle, runtime, root / f"vanilla-{size}", size, "vanilla", args.seed)
        live = root / f"ocean-{size}"
        generated = run(gradle, runtime, live, size, "generate", args.seed)
        reopened = run(gradle, runtime, live, size, "reopen", args.seed)
        for key in ("canvas", "exterior", "biomes"):
            if generated[key] != reopened[key]:
                raise SystemExit(f"{size * size} chunks: {key} changed after reopen")
        for key in ("exterior", "biomes"):
            if generated[key] != baseline[key]:
                raise SystemExit(f"{size * size} chunks: {key} differs from independent vanilla reference")
        print(f"PASS {size * size} native chunks, vanilla border and biomes, flush and reopen", flush=True)


if __name__ == "__main__":
    main()
