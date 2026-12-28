# OceanCanvas V1.28 for Minecraft Java 26.4.1

[Install bundle](https://github.com/trim316/OceanCanvas/releases/download/v1.28/OceanCanvas-V1.28-install.zip) | [JAR only](https://github.com/trim316/OceanCanvas/releases/download/v1.28/oceancanvas-26.4.1-v253.125.82.0.jar) | [Validation evidence](https://github.com/trim316/OceanCanvas/releases/download/v1.28/OceanCanvas-V1.28-evidence.zip)

Queue an automatic save and deep health check while the canvas is generating. The report remains available after restart. Scheduled deep checks now resume after restart. Back up before importing chunk locks. Older builds ignore protected.chunks and are unsafe for editing worlds that use it. Keep the same OceanCanvas release on server and clients.

## Install on a test copy first

1. Stop the game and server. Back up the entire save, data packs, config and client oceancanvas directory. Keep a separate copy before upgrading from 26.2. Opening a save in the new game can upgrade its data permanently.
2. Install Java 25, Fabric Loader 0.20.1 and Fabric API 0.170.0+26.4.1. Put [the mod JAR](https://github.com/trim316/OceanCanvas/releases/download/v1.28/oceancanvas-26.4.1-v253.125.82.0.jar) and Fabric API in the mods folder on the server and each client. Remove the previous mod JAR from that installation. No map mod is required.
3. For the optional Studio dimension place [the Studio ZIP](https://github.com/trim316/OceanCanvas/releases/download/v1.28/OceanCanvas-Studio-26.4.1.zip) in the world's datapacks folder. Replace the previous Studio pack before opening the copy.
4. For a new dedicated server, choose a new level name and add the following JVM options before -jar. For single player use the launcher profile's JVM arguments and create a new world. Keep these options on subsequent starts, including after expansion.

    -Doceancanvas.newSize=4000 -Doceancanvas.profile=overnight -Doceancanvas.vegetation=true

For maximum size use 20000 in place of 4000. Use the original creation size for an existing native world. Leave the historical production flattener disabled. Run generation without players when possible. Disk writes can delay ticks and the final flush can take longer than a normal tick.

## Queue an overnight check

Open **M → Generation → Overnight check** as an operator in the Overworld. Select **Queue once** to schedule a save and deep check after the current canvas finishes. Use **Status / report** to see progress or retrieve the latest report. The full text is also in chat. **Cancel queued** removes a waiting job. A running check owns its scan until it finishes.

The scheduler works on an already completed canvas too. Keep the computer awake and the server ticking. A paused game cannot progress. This queue does not start a new canvas, resume a manually paused job, change the launch profile or perform repairs. If the game closes during a scan, the scheduled scan resumes at its last completed checkpoint when the job, receipt, bounds and protection inputs match. After editing surveyed chunks, run a fresh scan. Manual scans do not resume. The report records the completion time in UTC, coverage, exclusions, missing records and first finding.

    /oceancanvas manager workflow overnight queue
    /oceancanvas manager workflow overnight status
    /oceancanvas manager workflow overnight cancel

For a recurring check, use the command below. It waits 60 minutes before the first run and repeats 1,440 minutes after each completion.

    /oceancanvas manager workflow add dailyCheck 60 1440 deep
    /oceancanvas manager workflow list
    /oceancanvas manager workflow cancel dailyCheck

Each deep job saves first. Repeated saves and scans can increase disk activity. Find the latest result in `oceancanvas-native/maintenance/NAME.report` and previous results in `NAME.log` inside the save folder. The one-time job uses `overnight` as its name. Older health and both tasks continue checking loaded chunks only. Remove pending deep jobs before downgrading to an older scheduler.

## Restore historical protections

Use a backed-up copy of a completed Overworld. Keep both the historical databases and current world. Do this before planning any terrain replacement. This tool cannot restore blocks already overwritten.

1. Open **M → Inspector / Go to → Selection tools → Legacy locks**.
2. Choose **Preview locks**. In the default 16 × 16 mode, purple cells contain proposed chunk locks and gold marks existing chunk locks. Switching to 512 × 512 protects entire regions. Inspect the map before confirming. Back out to discard the preview.
3. Choose **Confirm locks**. Existing locks and assignments remain in place. Reopen the map to check the protected regions.

To inspect individual chunk coordinates before confirming, run

    /oceancanvas manager workflow safeguards precise
    /oceancanvas manager workflow safeguards precise check 0 0
    /oceancanvas manager workflow safeguards precise confirm TOKEN

Use the following commands only for whole regions. The list shows up to twelve region coordinate pairs per page. Enter the token from the first command only after reviewing the proposed additions.

    /oceancanvas manager workflow safeguards
    /oceancanvas manager workflow safeguards list 1
    /oceancanvas manager workflow safeguards confirm TOKEN

The import combines classic and current Overworld player_zones.dat and protected_regions.dat. It considers active zones, saved structure bounds, pending protections, revalidation bounds and relocated structures. Precise mode uses polygon interiors when present. Otherwise it uses stored chunk runs or packed chunks when present, otherwise the bounding box. Polygon envelopes and whole-region locks can protect extra land. Historical files may contain retired protections, so review the union carefully. Inactive zones and areas outside the current canvas are ignored. Run another preview after expansion. The importer never removes locks or transfers owners, permissions, biome overrides or jobs. No database is required for a new world.

## Discover saved landmarks

Open the manager with **M**, then **Projects → Atlas**. In a completed canvas, operators can select **Find saved (15 chunks)** to search a square centered on the player. Click **Status** to see progress. If a preview has entries, **Add preview to Atlas** writes the bookmarks in one project history frame. **Cancel** discards the search. Use Reload after another operator changes the project.

Save the world first to include recent changes. Search uses the stored records, without loading terrain or requesting generation. It checks saved structure starts, samples biomes and terrain relief, and promotes implemented plans. It skips absent or incomplete chunks. The preview is shared between operators, expires after five minutes and is valid for one project revision. If the project would exceed 128 items or its encoded size limit, narrow the search or use a separate project backup.

Commands use chunk coordinates and a radius of 0 through 32. Use the same prefix for the search, status and confirmation.

    /oceancanvas manager workflow atlas saved 0 0 15
    /oceancanvas manager workflow atlas saved status
    /oceancanvas manager workflow atlas saved confirm TOKEN
    /oceancanvas manager workflow atlas saved cancel

Use `catalog` in place of `atlas` to collect only structure starts. For another managed dimension use a prefix such as `/oceancanvas manager workflow dimension ruby atlas saved`. An entry represents a discovery at the time of the scan. Labels and saved coordinates can reveal unexplored locations to project viewers.

## Read historical records

On a backup, run `/oceancanvas manager workflow records` to preview the conversion. Inspect the counts including any proposed protection changes. Append the confirmation token to build the searchable index. Search with `/oceancanvas manager workflow records find Harbor 1`. Save a copy of earlier index edits before reconverting.

The index includes operation history and harness runs, plus saved job state, job scope, pregen queue, recovery journal, restore state, player zones and protected region fields. Historical jobs remain inert. Inspect imported protection and zones before working on a migrated copy. This index does not automatically reinstate old jobs, access rights or protection rules. Use `records archive` to inspect unknown stores. Original files remain authoritative.

## Inspect a saved canvas

Open `/oceancanvas manager`, select **World Health**, cycle **Scope** to **deep**, and choose **Scan deep**. To narrow the scan, select regions on the map first and use **deep area**. Operators can also use the commands below.

- `/oceancanvas manager health scan deep` checks every eligible column and stops at the first discrepancy in each chunk.
- `/oceancanvas manager health result 0 0` shows the last saved survey classification at chunk X and Z. Use chunk coordinates, not block coordinates. The next saved scan replaces the results. Restarting clears them.
- `/oceancanvas manager health scan stored` starts a read-only scan on a completed Overworld.
- `/oceancanvas manager health status` reports progress and the first discrepancy.
- `/oceancanvas manager health scan cancel` stops scheduling reads.
- `/oceancanvas manager health export` saves diagnostics from an operator player.

The scan reads the latest stored records through Minecraft with at most 32 outstanding requests. Save first to include recent edits. It checks coordinates, completion, the lighting flag and heightmap lengths. Quick mode checks four columns and deep mode checks up to 256 columns in each eligible chunk for bedrock, sand, ocean biome, water or vegetation, floor and surface height. Boundary, protected, restored, structure and block-entity chunks skip the blank-ocean comparison. Missing records are flagged. A flag may reflect intentional construction. Check the coordinates before deciding on any repair. The scan does not change terrain or prove every block or light value is correct.

The [20K scan](https://github.com/trim316/OceanCanvas/blob/v1.28/release-evidence/v1.25/README.md) completed in 1 h 21 min 59 s. All 1,562,500 chunk records were present. It checked 389,464,064 columns, excluded 41,156 chunks from blank-ocean comparisons and flagged zero issues. This is separate from generation time.

## Choose a generation profile

**Ordered** limits Minecraft's background pool to one worker. Use it for the closest comparison with a vanilla world running the same settings. It can slow other background work. **Parallel** leaves the worker pool at its normal size. Both retain the native pregen queue. Minecraft feature placement can vary between worlds with the same seed, even without OceanCanvas.

For a new 4,000-block single-player world in Ordered mode, use these launcher JVM arguments in a dedicated Fabric profile.

    -Dmax.bg.threads=1 -Doceancanvas.newSize=4000 -Doceancanvas.profile=overnight -Doceancanvas.vegetation=true

For a server, extract the bundle beside the Fabric server launcher. Choose one of the included .args files. For example, start a new 20,000-block server with Java 25 using

    java -Xmx5G @Ordered-20000.args -jar fabric-server-launch.jar nogui

Adjust the launcher filename for your installation. Use a new server directory and save name. Do not put the installation ZIP or the Studio ZIP in mods.

### Optional Windows setup

Run the included PowerShell script from the extracted bundle after installing Fabric and Fabric API. Replace the example instance path with your own.

    .\Install-OceanCanvas.ps1 -Instance 'D:\Minecraft\Ocean' -Width 4000 -Profile Ordered -WhatIf

Remove -WhatIf to copy the verified JAR. Paste the printed JVM options into the launcher. Use -ClientOnly for a multiplayer client. The installer inspects Fabric mod IDs and the API version, rejects conflicting JARs and never overwrites an existing file. It does not install Java or Fabric, start the game or edit worlds.

## Operate

Open **M** or **/ocmap**. Use an operator account for changes. Use the Generation page for pause and resume. Preview an expansion under **Grow / files** before confirming. Check the retained and protected counts. Keep a stopped backup before using recovery.

| Command | Purpose |
| --- | --- |
| /oceancanvas status | Read native progress |
| /oceancanvas manager forecast | Report background worker limit, MSPT, heap and recent generation estimates |
| /oceancanvas manager health scan nearby | Check nearby loaded chunks as an operator player |
| /oceancanvas diagnostics | Save a diagnostic bundle |
| /oceancanvas manager | Inspect boundaries and the region revision |
| /oceancanvas manager workflow records archive | Preview historical record conversion |
| /oceancanvas manager workflow records archive find Harbor 1 | Search converted records |
| /oceancanvas manager workflow dimension ruby status | Inspect an existing Ruby dimension |

For more commands see the [earlier feature guide](https://github.com/trim316/OceanCanvas/blob/v1.20/release/v1.20/README.md). Use the game, loader and installation settings above for this build.

## Project transfer

Use **Timeline + art + photos** in Projects for a complete supported history export. Copy the .oceanproject file to the destination client and import into an empty project. Keep the original. The archive includes up to 32 history frames, linked originals and available journal PNGs. Media limits are 1,024 files, 32 MiB per file and 128 MiB total. The history and command envelopes also have size limits. An archive cannot recreate missing source bytes or infer the meaning of unknown legacy records. It does not include the Minecraft world.

## Measurements and limits

V1.28 adds 16 × 16 chunk protection for historical imports and restart checkpoints for scheduled deep surveys. On this build, ordered generation took 292.603 seconds for 4,000 × 4,000 and 5,089.992 seconds for 20,000 × 20,000. The 20K scan checked 389,464,064 columns with no missing records or flagged issues.

Older versions ignore imported chunk locks. Keep a complete pre-upgrade backup. Importing locks does not restore owners, permissions, biome overrides or historical jobs. Missing media still needs an original file. Exterior decoration can vary with vanilla scheduling.

| Run | Time through completion receipt |
| --- | ---: |
| 4,000 ordered, V1.28 | 4 min 52.603 s |
| 20,000 ordered, V1.28 | 1 h 24 min 49.992 s |
| 500 ordered, V1.22 | 26.300 s |
| 4,000 ordered, V1.21 | 5 min 13.465 s |
| 20,000 ordered, V1.22 | 1 h 23 min 34.484 s |
| 4,000 parallel, V1.21 | 2 min 54.025 s |
| 20,000 parallel, V1.21 | 1 h 11 min 44.208 s |

The tests used seed 4182026, a 5 GiB heap, ten active processors, vegetation enabled and view and simulation distances of two. Measurements exclude startup and the independent save audit. Earlier benchmarks are historical measurements. The [JAR comparison](https://github.com/trim316/OceanCanvas/blob/v1.28/scripts/native/v128_checks.py) checks all entries and identifies changes including the new protection checks and survey persistence.

The forecast uses four to twelve recent throughput observations. The displayed range converts a Student t interval for mean rate into minutes remaining. Tick times and disk waits can be correlated, so this is a planning estimate. A stalled or highly variable sample may show ETA unstable. Keep the generation page open or poll the command every few seconds for new samples.

In the ordered 4,000-block test all eight exterior samples matched vanilla block states, biomes, structure records and heightmaps. In the 500-block test two independent vanilla controls matched all eight samples. A third differed at 17 leaf-litter cells in one corner chunk. Parallel vanilla controls also differed from one another. Do not rely on identical decorative details across runs or assume a settings change rewrites existing chunks.

Loaded scopes inspect available terrain. The larger offline audits are separate. Project exports have size limits and cannot reconstruct missing original files. [Roadmap reconciliation](https://github.com/trim316/OceanCanvas/blob/v1.28/docs/roadmap.md) lists evidence and limits.
