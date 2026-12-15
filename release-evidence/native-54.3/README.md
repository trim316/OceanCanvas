# Native dedicated server diagnostics

[Tested binary and commands](../../release/v1.0/README.md) · [Source](https://github.com/trim316/OceanCanvas/tree/d6b1b4f55ed903d8761584b101500471690bfc99/production-src)

All four stages used the same installed JAR, Minecraft 26.2, Fabric Loader 0.19.3, Fabric API 0.157.0+26.2 and Java 25. Each began from a fresh directory on Windows with seed 4182026, ten visible processors, 5 GB heap, periodic G1, vegetation and overnight pacing.

| Width | Chunks | Generation through save | Time through receipt | Result |
| --- | ---: | ---: | ---: | --- |
| [500](500/report.json) | 1,024 | 24.354 s | 24.361 s | Passed |
| [4,000](4000/report.json) | 62,500 | 372.447 s | 372.455 s | Passed |
| [5,000](5000/report.json) | 98,596 | 652.247 s | 652.453 s | Passed |
| [20,000](20000/report.json) | 1,562,500 | 4501.998 s | 4502.051 s | Passed |

The fresh 20k run supplies both the scale and overnight measurement. The server checked 19,936 edge chunks, requested 186 light updates and finished with zero pending light checks or tickets. Its final save delayed ticks by 9.6 seconds. The historical acceptance script warned about the absent legacy LIGHT-DIAG summary. Native jobs use Minecraft lighting. The [disk audit](20000/save-audit.txt) checked 398,800,821 open-water columns at Y 48–63 and excluded 1,199,179 obstructed columns. Light above the direct profile needed an adjacent brighter source. This checks support, not exact attenuation at every exterior face.

The overnight world UUID was a3a3be17-2476-4c7a-b04c-114aaddaae58. A stopped copy reopened as complete without new generation. Commands confirmed sand at Y 40, water at Y 62 and the ocean biome at the center. The creation receipt stayed unchanged.

[Gameplay log excerpts](gameplay.txt) cover a separate 500-block pause, drain, resume and interrupted restart, a 4k region restore and rewipe, and a repair on an earlier vegetated test save using this JAR. A test-only player probe observed a new guardian in the monument. The probe is absent from the distributed JAR.

## Recheck

Run `python scripts/native/native_diagnostics.py` from the repository root with Python 3.12. Each observations.zip comes from its own world. Each diagnostics.zip has copies of that world's receipts and log excerpts with machine paths removed. Original log hashes remain in report.json. The local --original check uses private runtime.zip files with the full logs. For a newly stopped stage, verify_stage.py also needs nbtlib, numpy, the server lab directory, original JAR, width and a new output directory.

## Certification boundary

These results cover the native engine. [Project readiness](../../production-src/src/main/java/net/oceancanvas/mod/project/OceanCanvasReleaseReadiness.java) requires recorded OC-R001 through OC-R009 evidence on the target world before OC-R010 can pass. Native mode does not register the project certification commands. The project health, deployment, stewardship, real-client and hardening matrices have no complete runtime record here. No READY marker or project-wide PASS is asserted.
