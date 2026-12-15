# Vegetated native worlds and performance evidence

These measurements apply to Minecraft Java 26.2 on a Windows dedicated Fabric server. The test used Java 25, Loader 0.19.3, Fabric API 0.157.0+26.2, ten visible processors, 5 GB maximum heap, seed 261203, structures enabled, the overnight profile and vegetation enabled. The generator was beta 1 at 5e3e6efb0facfc0c1e8dd3adb0e9d2940e577502 with SHA-256 4c6de789b6a209815b76b61d71ee524d46877b6f68ec64690a2d8371a9150e7f. Beta 2 changed offline region checking and legacy version reporting. Native generation bytecode matched. Use beta 2 for the crossing check.

| Fresh world | Chunks | Elapsed through final save | Sky samples | Shipwreck starts | Monument starts |
| --- | ---: | ---: | ---: | ---: | ---: |
| 4,000 square | 62,500 | 160.920 s | 57 | 90 | 58 |
| 20,000 square | 1,562,500 | 4,070.763 s | 1,436 | 2,532 | 1,463 |

The large job used one new world and one server launch. The Gradle task including startup and shutdown took 1h 8m 35s. Heap pressure paused admission early. Around three minutes into the run an operator enabled periodic G1 collection on the test JVM with G1PeriodicGCInterval=3000. Admission resumed. No restart or progress reset occurred. This run is evidence for throughput with that adjustment. Start with the documented JVM options to avoid relying on manual intervention.

All canvas chunk records passed the serialized checks for full status, coordinates, lighting flag, 24 ocean palettes and four heightmaps. Live generation checked column heights. Sampled sky checks compare two vertical levels. Counts of starts do not prove every piece or loot table is intact. Two edge diagnostics reported missing mob spawner entities at block coordinates (-4003, -52, -9937) and (2322, -9, 9936). The final two chunks had expected canvas palettes and no saved block entities. Perimeter structure references and incomplete crossing builds remain a known risk.

On a separate copy of the central regions of the new 4k archive, beta 2 restored two missing monument blocks and six positions inside a shipwreck box including a missing chest. Only a plank and chest were deliberately removed there. Snapshot repair can also restore incidental changes such as vegetation inside the box. Review preview counts. The changed obsidian, adjacent inventory of seven diamonds and restored loot table survived restart. A simulated player on the reopened copy saw one new natural guardian in the monument after three ordinary ticks. No test mods are in the distributed JAR.

The production policy requires a specific scheduler, exact-build diagnostics and additional stage sizes. This evidence does not constitute that certification. The desktop graphical client and full modpack combinations remain untested.

## Using the local Creative archives

Extract one ZIP into a new saves folder with level.dat at its root. Do not put a world ZIP in mods. Both archives enable Creative and commands. The generated 20k world needs extra room for extraction and backups. Use a drive with at least 12 GB free. Keep the ZIP unchanged. To use the server repair tool, supply a matching backup, set the size and enable vegetation. Do not combine a blank recovery archive with a vegetated world.

Each axis spans -2000 to 1999 or -10000 to 9999. The sand surface is Y 40, and water ends at Y 62. Try /tp @s -304 75 -304 or /tp @s -240 75 -144 on the 4k world.

## Rechecking an untouched native save

With Python 3.12 and nbtlib installed, run the read-only checker from the repository root. Supply the stopped world directory, size and original server log.

    python scripts/native/check_native_save.py Canvas 20000 generation.log

The checker expects the native ocean surface and cannot assess a modified world, restored vanilla region, arbitrary modpack or every light value. It reads trusted Anvil files. The diagnostic checks are specific to the current save format.

## Selected server and audit output

```text
[19:49:49] [Server thread/INFO]: OC native READY 0/62500 queued=0 rules=1 limit=128 rate=16 limiter=NONE
[19:52:33] [Server thread/INFO]: OC finished COMPLETE 62500/62500 queued=0 rules=1 limit=128 rate=128 limiter=IO elapsedMs=160920
BUILD SUCCESSFUL in 3m 15s
PASS 62500 FULL, lit, coordinates, 24 ocean palettes and 4 heightmaps per chunk
Sky samples 57 worldgen diagnostic chunks cleared []
[19:52:44] [Server thread/INFO]: OC native READY 0/1562500 queued=0 rules=1 limit=128 rate=16 limiter=NONE
[19:53:23] [Worker-Main-7/ERROR]: Failed to fetch mob spawner entity at (-4003, -52, -9937)
[20:05:02] [Server thread/INFO]: OC progress RUNNING 262144/1562500 queued=106 rules=1 limit=128 rate=101 limiter=IO elapsedMs=734306
[20:15:45] [Server thread/INFO]: OC progress RUNNING 524288/1562500 queued=29 rules=1 limit=128 rate=128 limiter=TICKETS elapsedMs=1377630
[20:38:06] [Server thread/INFO]: OC progress RUNNING 1048576/1562500 queued=25 rules=1 limit=128 rate=76 limiter=IO elapsedMs=2718034
[20:59:10] [Worker-Main-7/ERROR]: Failed to fetch mob spawner entity at (2322, -9, 9936)
[21:00:15] [Server thread/INFO]: OC progress RUNNING 1561600/1562500 queued=127 rules=1 limit=128 rate=30 limiter=MULTIPLE elapsedMs=4047180
[21:00:38] [Server thread/INFO]: OC finished COMPLETE 1562500/1562500 queued=0 rules=1 limit=128 rate=2 limiter=MULTIPLE elapsedMs=4070763
BUILD SUCCESSFUL in 1h 8m 35s
PASS 1562500 FULL, lit, coordinates, 24 ocean palettes and 4 heightmaps per chunk
Sky samples 1436 worldgen diagnostic chunks cleared [(-251, -622), (145, 621)]
PASS CRC 4825 files 6755069565 bytes expanded
[21:02:09] [Server thread/INFO]: OceanCanvas repaired minecraft:monument blocks=2 chests=0 preserved=1
[21:02:10] [Server thread/INFO]: OceanCanvas repaired minecraft:shipwreck blocks=6 chests=1 preserved=0
PASS repair phase 1
BUILD SUCCESSFUL in 29s
PASS repair phase 2
BUILD SUCCESSFUL in 15s
[21:02:43] [Server thread/INFO]: [STDOUT]: TICK_TEST baseline=0 players=1
[21:02:43] [Server thread/INFO]: [STDOUT]: TICK_TEST_RESULT ticks=3 new_guardians=1
BUILD SUCCESSFUL in 16s

Local ZIP SHA-256
27CE296693EA84130F574B75A2375B0F7838F4650E845D1EFB44C3682307E6C4  OceanCanvas-Vegetated-20000.zip
F88179BEAA3E8A88682B5C8218C9050C9C07D1086BC6504C4EEBB4C7B0066DE2  OceanCanvas-Vegetated-4000.zip
```
