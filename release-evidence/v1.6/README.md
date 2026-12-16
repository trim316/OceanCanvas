# Maximum expansion and interrupted recovery

[Release guide](../../release/v1.6/README.md) | [Runtime excerpts](runtime.txt) | [Offline audit](audit.txt) | [Scale diagnostics](generation.properties)

Source f9ce775ed2b92578e11158a4650cf55fb386af1c. Java 25, Fabric Loader 0.19.3, Fabric API 0.157.0+26.2 and Minecraft Java 26.2. Build 26.2-v253.125.60.0 passed 48 automated tests. All worlds were disposable. The expansion used Windows, a 5 GB server heap, ten visible processors, the overnight profile, seed 4182026, vegetation and original newSize 500.

## What ran

The V1.5 890 by 500 test save already contained a completed eastward expansion, a project and a region lock. For the second stage the harness placed an expansion request in a copy. This tested server execution at full size. The in-game queue was already exercised at small scale. The outer rectangle was [-10000,10000) on each axis.

| Allocation | Positions |
|---|---:|
| Prior rectangle including retained positions | 1,792 |
| Additional protected positions | 512 |
| Other previously saved positions | 2,328 |
| New generation targets | 1,557,868 |
| Total grid | 1,562,500 |

The [eligibility checker](../../scripts/native/expansion/check_mask.py) reconstructed the mask from the parent Anvil headers, locks and bounds. Target SHA-256 was 66a5c12f2431531acfc280141b1388a68536481d99b75230013a6233628746b9 before restart and after save.

After the last observed checkpoint at 5,120, the test server JVM was forcibly terminated. The original harness missed its progress marker, so the uniquely tagged test process was stopped directly and its restart launched separately. The [harness](../../scripts/native/expansion/max_stage.py) now matches the actual log format. The first Gradle failure is expected. No completion receipt existed. Recovery reopened operation 85e10e8b-624a-4788-b376-1c922921119f, rechecked from zero and completed all new targets. Final save and queue drain took place within the measured 4,281.264 s. The scheduler diagnostic precedes the final log by 132 ms. Elapsed wall time from initial job start through interruption to save was about 4,335 s. Power loss and filesystem damage were not simulated.

The [audit](../../scripts/native/check_native_save.py) checked the receipt, target count, coordinates, serialized full and lit flags, ocean biome palettes and four heightmap arrays for all targets. It checked sky profiles over 397,619,885 open-water columns and excluded 1,194,323 obstructed columns. Both coordinates in Minecraft's terrain-read warnings passed supplemental checks. Structure records include 2,525 shipwreck and 1,460 monument starts. Starts alone do not certify intact structures or loot. The audit checks array presence and length, not every height value. The in-engine verifier checked heights during generation.

## Build applicability

The scale JAR SHA-256 was d1aa7939b86688f1a376dec081078179962b74e5b71b20b6e97c20c46625b475. The [release JAR](../../release/v1.6/JAR-SHA256.txt) includes later UI, health, planning, project transfer and archive assignment changes. Binary comparison found no change in generation, target selection, lighting, pacing, checkpoint or save logic. RegionProtection changed for archive names and lock enforcement. The scale fixture used an ordinary existing lock. [Class hashes](scale-classes.json) and [checks](../../scripts/native/reconciliation_checks.py) document the comparison. The release JAR independently [reopened a full copy](../../scripts/native/expansion/reopen_max.py) at 1,559,212 managed chunks with zero queued. Earlier V1.0 through V1.5 results describe their own builds.

## Release client tests

The [Minecraft probe](../../scripts/native/reconcile) exercised four-point tile generation, a photo gallery, export of an HTML Atlas, scoped scans, study modes and a separate client importing 51 paths with a bundled image. The resulting NBT contained all 51 paths and the original image hash matched the installed client cache. The initial single-chunk fixture landed on a protected position and correctly received no coverage. The final fixture used an unlocked position. No real player files are included.

![Scoped health](health.png)
![Study](study.png)
![Route analysis](cut-fill.png)
