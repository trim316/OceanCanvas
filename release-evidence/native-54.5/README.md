# Integrated Fabric build 26.2-v253.125.54.5

[Source](https://github.com/trim316/OceanCanvas/tree/44b756de3ff70fe066c0ec49a409728e7399e79d) · [Install and operate](../../release/26.2-v253.125.54.5/README.md) · [Client and recovery excerpts](gameplay.txt) · [Project audit](project-audit.txt)

## Native engine

All runs used the same installed JAR on a local Windows machine with Java 25, ten visible processors, 5 GB maximum heap, periodic G1, overnight pacing and vegetation. Each lab started with an empty world directory and seed 4182026. Generation times include final save. Server startup, shutdown and subsequent independent checks are separate.

| Width | Chunks | Elapsed seconds | Save audit |
| --- | ---: | ---: | --- |
| [500](500/report.json) | 1,024 | 26.278 | [Passed](500/save-audit.txt) |
| [4,000](4000/report.json) | 62,500 | 222.127 | [Passed](4000/save-audit.txt) |
| [5,000](5000/report.json) | 98,596 | 448.510 | [Passed](5000/save-audit.txt) |
| [20,000](20000/report.json) | 1,562,500 | 4,148.236 | [Passed](20000/save-audit.txt) |

The fresh overnight world also supplies the full-scale measurement. Its UUID is 4e0373cb-c0f3-4060-98ce-c0e8aa370366. The [original runtime bundle](20000/observations.zip) binds save identity, binary and completion. The historical log checker warns that the native engine has no legacy LIGHT-DIAG summary. The engine checked 19,936 boundary chunks and requested 58,853 light updates with no pending work at completion. The final save delayed ticks by 18.139 seconds.

The independent audit examined all chunk statuses, light flags, positions, ocean palettes and four heightmap signatures. It checked 398,800,821 open-water columns at Y 48–63. It excluded 1,199,179 obstructed columns from this test and verified support from brighter neighbors for 36,595 cells. The prior 54.4 build failed this check. At (-10000, 53, -3600) the stopped 54.5 world has level 5 and a fully lit neighboring vanilla chunk. The new perimeter tickets generate one additional ring of full chunks using vanilla terrain outside the square.

The count of structure records includes 2,534 shipwrecks and 1,466 monuments. A stopped copy reopened as complete without starting another job. The server checked center sand, water and ocean biome, located a monument and shipwreck, protected region (-20,-20), refused a stale unlock and accepted a current unlock.

## Gameplay and limits

A separate Minecraft 26.2 client joined a local server on a 500-block copy. The automated probe exercised the real screen, read-only view, operator control, confirmation and stale selection. A second fresh 500 job survived an orderly pause, drain, resume, stop and restart. Neither test emulates a hard power loss.

On a disposable vegetated world, lock changes invalidated repair authorization. Shipwreck treasure, an edited chest with seven diamonds and monument repairs persisted through restart. A test player probe observed a new guardian in five ticks. A 4k archive from the earlier native release exercised migration and copy-only regeneration. Restore and Rewipe took 36.504 and 16.207 seconds excluding offline copying. All 132 adjacent chunks matched in compared fields. Inside, 242 chunks differed in water and aquatic plant placement. Structure data, block entities and heightmaps matched. This comparison does not cover every entity, light array or scheduled tick.

The [subsequent audit](certification) passed after deployment and recovery tests. The initial project audit ran using a test-only server entrypoint on the restarted overnight copy. It reported OC-R005 and OC-R010 blocked and eight gates requiring runtime records. That first copy had no verified Gaea and WorldPainter deployment. That initial audit alone did not authorize a project-wide V1.0 certification.

## Reproduction

Run `python scripts/native/native_diagnostics.py --integrated` from the repository root. Public diagnostics.zip files omit machine-specific path lines. Original hashes are in each report. The private --original option needs the original runtime.zip files. Stage revalidation uses verify_stage.py with Python 3.12, nbtlib and numpy. The client harness is in scripts/native/client and the readiness probe is in scripts/native/project-audit. Keep test mods out of real worlds.
