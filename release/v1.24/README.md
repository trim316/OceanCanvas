# OceanCanvas V1.24 for Minecraft Java 26.4.1

[Install bundle](https://github.com/trim316/OceanCanvas/releases/download/v1.24/OceanCanvas-V1.24-install.zip) | [JAR only](https://github.com/trim316/OceanCanvas/releases/download/v1.24/oceancanvas-26.4.1-v253.125.78.0.jar) | [Validation evidence](https://github.com/trim316/OceanCanvas/releases/download/v1.24/OceanCanvas-V1.24-evidence.zip)

World Health now checks all 256 columns of each eligible saved chunk in deep mode. It can cover your selected regions or the entire completed Overworld canvas. There is no change to the save schema, packet layout or terrain generator. Keep the same OceanCanvas release on server and clients.

## Install on a test copy first

1. Stop the game and server. Back up the entire save, data packs, config and client oceancanvas directory. Keep a separate copy before upgrading from 26.2. Opening a save in the new game can upgrade its data permanently.
2. Install Java 25, Fabric Loader 0.20.1 and Fabric API 0.170.0+26.4.1. Put [the mod JAR](https://github.com/trim316/OceanCanvas/releases/download/v1.24/oceancanvas-26.4.1-v253.125.78.0.jar) and Fabric API in the mods folder on the server and each client. Remove the previous mod JAR from that installation. No map mod is required.
3. For the optional Studio dimension place [the Studio ZIP](https://github.com/trim316/OceanCanvas/releases/download/v1.24/OceanCanvas-Studio-26.4.1.zip) in the world's datapacks folder. Replace the previous Studio pack before opening the copy.
4. For a new dedicated server, choose a new level name and add the following JVM options before -jar. For single player use the launcher profile's JVM arguments and create a new world. Keep these options on subsequent starts, including after expansion.

    -Doceancanvas.newSize=4000 -Doceancanvas.profile=overnight -Doceancanvas.vegetation=true

For maximum size use 20000 in place of 4000. Use the original creation size for an existing native world. Leave the historical production flattener disabled. Run generation without players when possible. Disk writes can delay ticks and the final flush can take longer than a normal tick.

## Inspect a saved canvas

Open `/oceancanvas manager`, select **World Health**, cycle **Scope** to **deep**, and choose **Scan deep**. To narrow the scan, select regions on the map first and use **deep area**. Operators can also use the commands below.

- `/oceancanvas manager health scan deep` checks every eligible column and stops at the first discrepancy in each chunk.
- `/oceancanvas manager health result 0 0` shows the last saved survey classification at chunk X and Z. Use chunk coordinates, not block coordinates. The next saved scan replaces the results. Restarting clears them.
- `/oceancanvas manager health scan stored` starts a read-only scan on a completed Overworld.
- `/oceancanvas manager health status` reports progress and the first discrepancy.
- `/oceancanvas manager health scan cancel` stops scheduling reads.
- `/oceancanvas manager health export` saves diagnostics from an operator player.

The scan reads the latest stored records through Minecraft with at most 32 outstanding requests. Save first to include recent edits. It checks coordinates, completion, the lighting flag and heightmap lengths. Quick mode checks four columns and deep mode checks up to 256 columns in each eligible chunk for bedrock, sand, ocean biome, water or vegetation, floor and surface height. Boundary, protected, restored, structure and block-entity chunks skip the blank-ocean comparison. Missing records are flagged. A flag may reflect intentional construction. Check the coordinates before deciding on any repair. The scan does not change terrain or prove every block or light value is correct.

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

| Run | Time through completion receipt |
| --- | ---: |
| 500 ordered, V1.22 | 26.300 s |
| 4,000 ordered, V1.21 | 5 min 13.465 s |
| 20,000 ordered, V1.22 | 1 h 23 min 34.484 s |
| 4,000 parallel, V1.21 | 2 min 54.025 s |
| 20,000 parallel, V1.21 | 1 h 11 min 44.208 s |

The tests used seed 4182026, a 5 GiB heap, ten active processors, vegetation enabled and view and simulation distances of two. Measurements exclude startup and the independent save audit. Previous results apply to the unchanged generation code. The [JAR comparison](https://github.com/trim316/OceanCanvas/blob/v1.24/scripts/native/v124_checks.py) checks all entries and allows only the saved scan, World Health, manager screen and selection handler classes and version strings to differ.

The forecast uses four to twelve recent throughput observations. The displayed range converts a Student t interval for mean rate into minutes remaining. Tick times and disk waits can be correlated, so this is a planning estimate. A stalled or highly variable sample may show ETA unstable. Keep the generation page open or poll the command every few seconds for new samples.

In the ordered 4,000-block test all eight exterior samples matched vanilla block states, biomes, structure records and heightmaps. In the 500-block test two independent vanilla controls matched all eight samples. A third differed at 17 leaf-litter cells in one corner chunk. Parallel vanilla controls also differed from one another. Do not rely on identical decorative details across runs or assume a settings change rewrites existing chunks.

Loaded scopes inspect available terrain. The larger offline audits are separate. Project exports have size limits and cannot reconstruct missing original files. [Roadmap reconciliation](https://github.com/trim316/OceanCanvas/blob/v1.24/docs/roadmap.md) lists evidence and limits.
