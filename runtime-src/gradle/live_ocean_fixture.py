"""Run the V2 Fabric live fixture in fresh local directories."""
import argparse
import os
from pathlib import Path
import subprocess
import tempfile
import time


def run(gradle, runtime, directory, size, phase, seed, serial_worldgen, unaligned=False):
    protection_phase = phase in ("protect-edit", "protect-reopen")
    if phase != "reopen" and not protection_phase:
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
             f"-PliveOceanPhase={phase}", *(["-PliveOceanSerialWorldgen"] if serial_worldgen else []),
             *(["-PliveOceanUnaligned"] if unaligned else [])],
            cwd=runtime, stdout=output, stderr=subprocess.STDOUT, check=True, timeout=240,
        )
    result_file = directory / f"{phase}.result"
    if any(directory.glob("crash-reports/crash-*.txt")):
        raise SystemExit(f"Server crashed during {phase}. See {log}")
    if not result_file.is_file():
        raise SystemExit(f"Server exited without a {phase} result. See {log}")
    result = dict(line.split("=", 1) for line in result_file.read_text().splitlines())
    if protection_phase:
        if result.get("protectedEdit") != "preserved":
            raise SystemExit(f"Missing protected edit evidence for {phase}. See {log}")
        print(f"PASS {phase}, protected edit preserved", flush=True)
        return result
    print(f"{size * size} chunks, seed {seed}, {phase}: "
          f"request {result['chunkRequestMillis']} ms, flush {result['flushMillis']} ms, "
          f"wall {time.monotonic() - start:.1f} s, installed {result['installed']}, "
          f"discarded block entities {result['discardedBlockEntities']}", flush=True)
    return result


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--sides", nargs="+", type=int, choices=[1, 4, 9, 16])
    parser.add_argument("--seed", type=int, default=261202)
    parser.add_argument("--gradle", type=Path)
    mode = parser.add_mutually_exclusive_group()
    mode.add_argument("--boundary", action="store_true", help="test post-generation painting on 1 or 16 chunks")
    mode.add_argument("--hybrid", action="store_true", help="test native interior and post-generation boundary")
    parser.add_argument("--unaligned", action="store_true", help="inset the boundary fixture on all four sides")
    parser.add_argument("--protection", action="store_true", help="verify a protected edit across another restart")
    args = parser.parse_args()
    sides = args.sides or ([9, 16] if args.hybrid else [1, 4] if args.boundary else [1, 4, 16])
    if args.boundary and any(side not in (1, 4) for side in sides):
        parser.error("--boundary requires --sides 1, 4, or both")
    if args.hybrid and any(side not in (9, 16) for side in sides):
        parser.error("--hybrid requires --sides 9, 16, or both")
    if args.unaligned and not args.boundary:
        parser.error("--unaligned requires --boundary")
    if args.protection and (not args.unaligned or sides != [1]):
        parser.error("--protection requires --boundary --unaligned --sides 1")
    phase = "hybrid" if args.hybrid else "boundary" if args.boundary else "generate"
    paint = args.boundary or args.hybrid
    runtime = Path(__file__).resolve().parents[1]
    gradle = args.gradle.resolve() if args.gradle else runtime / ("gradlew.bat" if os.name == "nt" else "gradlew")
    root = Path(tempfile.mkdtemp(prefix="oceancanvas-v2-")).resolve()
    print(f"Disposable fixture directory: {root}", flush=True)
    for size in sides:
        reference_phase = "hybrid-reference" if args.hybrid else "vanilla"
        baseline = run(gradle, runtime, root / f"vanilla-{size}", size, reference_phase, args.seed, paint, args.unaligned)
        live = root / f"ocean-{size}"
        generated = run(gradle, runtime, live, size, phase, args.seed, paint, args.unaligned)
        if args.hybrid and generated["exteriorAtBarrier"] != baseline["exteriorAtBarrier"]:
            raise SystemExit(f"{size * size} chunks: exterior differs from vanilla before native substitution")
        reopened = run(gradle, runtime, live, size, "reopen", args.seed, paint, args.unaligned)
        if args.hybrid and (generated["playerTraversal"] != "true" or reopened["playerTraversal"] != "true"):
            raise SystemExit(f"{size * size} chunks: missing player traversal evidence")
        for key in ("canvas", "exterior", "biomes"):
            if generated[key] != reopened[key]:
                raise SystemExit(f"{size * size} chunks: {key} changed after reopen")
        if paint:
            if generated["exteriorBeforePaint"] != baseline["exterior"]:
                raise SystemExit(f"{size * size} chunks: exterior differs from vanilla before painting")
            if generated["exteriorBeforePaint"] != generated["exterior"]:
                raise SystemExit(f"{size * size} chunks: exterior changed during painting")
        for key in ("exterior", "biomes"):
            if generated[key] != baseline[key]:
                raise SystemExit(f"{size * size} chunks: {key} differs from independent vanilla reference")
        print(f"PASS {size * size} {phase} chunks, vanilla border and biomes, flush and reopen", flush=True)
        if args.protection:
            run(gradle, runtime, live, size, "protect-edit", args.seed, paint, args.unaligned)
            run(gradle, runtime, live, size, "protect-reopen", args.seed, paint, args.unaligned)


if __name__ == "__main__":
    main()
