# OceanCanvas V1.21 for Minecraft Java 26.4.1

## Install on a test copy first

1. Stop the game and server. Back up the entire save, data packs, config and client oceancanvas directory. Keep a separate copy before upgrading from 26.2. Opening a save in the new game can upgrade its data permanently.
2. Install Java 25, Fabric Loader 0.20.1 and Fabric API 0.170.0+26.4.1. Put [the mod JAR](https://github.com/trim316/OceanCanvas/releases/download/v1.21/oceancanvas-26.4.1-v253.125.75.0.jar) and Fabric API in the mods folder on the server and each client. Remove the previous mod JAR from that installation. No map mod is required.
3. For the optional Studio dimension place [the Studio ZIP](https://github.com/trim316/OceanCanvas/releases/download/v1.21/OceanCanvas-Studio-26.4.1.zip) in the world's datapacks folder. Replace the previous Studio pack before opening the copy.
4. For a new dedicated server, choose a new level name and add the following JVM options before -jar. For single player use the launcher profile's JVM arguments and create a new world. Keep these options on subsequent starts, including after expansion.

    -Doceancanvas.newSize=4000 -Doceancanvas.profile=overnight -Doceancanvas.vegetation=true

For maximum size use 20000 in place of 4000. Use the original creation size for an existing native world. Leave the historical production flattener disabled. Run generation without players when possible. Disk writes can delay ticks and the final flush can take longer than a normal tick.

## Operate

Open **M** or **/ocmap**. Use an operator account for changes. Use the Generation page for pause and resume. Preview an expansion under **Grow / files** before confirming. Check the retained and protected counts. Keep a stopped backup before using recovery.

| Command | Purpose |
| --- | --- |
| /oceancanvas status | Read native progress |
| /oceancanvas diagnostics | Save a diagnostic bundle |
| /oceancanvas manager | Inspect boundaries and the region revision |
| /oceancanvas manager workflow records archive | Preview historical record conversion |
| /oceancanvas manager workflow records archive find Harbor 1 | Search converted records |
| /oceancanvas manager workflow dimension ruby status | Inspect an existing Ruby dimension |

For more commands see the [earlier feature guide](https://github.com/trim316/OceanCanvas/blob/v1.20/release/v1.20/README.md). Use the game, loader and installation settings above for this build.

## Project transfer

Use **Timeline + art + photos** in Projects for a complete supported history export. Copy the .oceanproject file to the destination client and import into an empty project. Keep the original. The archive includes up to 32 history frames, linked originals and available journal PNGs. Media limits are 1,024 files, 32 MiB per file and 128 MiB total. The history and command envelopes also have size limits. An archive cannot recreate missing source bytes or infer the meaning of unknown legacy records. It does not include the Minecraft world.

## V1.21 validation and limits

Build v253.125.75.0 comes from [0697aab](https://github.com/trim316/OceanCanvas/commit/0697aab00c87ace905678bbe0a75fbdcd5472b8b). [Download evidence](https://github.com/trim316/OceanCanvas/releases/download/v1.21/OceanCanvas-V1.21-evidence.zip).

| Overworld width | Full, lit chunks | Time through completion receipt |
| --- | ---: | ---: |
| 500 | 1,024 | 17.240 s |
| 4,000 | 62,500 | 2 min 54.025 s |
| 5,000 | 98,596 | 5 min 18.125 s |
| 20,000 | 1,562,500 | 1 h 11 min 44.208 s |

These dedicated server measurements used seed 4182026, Java 25, a 5 GiB heap, ten active processors, view and simulation distances of two, the overnight profile and vegetation enabled. Times exclude startup and the independent disk audit. Performance depends on hardware and competing disk activity.

The maximum save passed checks across 400 million columns. The audit checked coordinates, ocean cells, four heightmaps and lighting. It excluded 1,199,179 obstructed or structure columns from the open-water sky profile. A separate restart found a monument and shipwreck, checked water, sand and biome, and verified protection, stale revision refusal and unlock. A smaller live recovery restored Ruby without changing Cove. Both dimensions retained their blocks after restart.

Client tests covered independent planning layers, expansion forecasts, Timeline transfer, a reference original and a journal screenshot. The migration test imported four historical workspace records. Test upgrades on copies. Unknown schemas, missing originals and arbitrary third-party databases are outside this evidence.

## Additional certification on the published JAR

[Download the follow-up evidence](https://github.com/trim316/OceanCanvas/releases/download/v1.21/OceanCanvas-V1.21-follow-up.zip) or [review the methods and workflow links](https://github.com/trim316/OceanCanvas/tree/main/release-evidence/v1.21/recertification).

* Studio and Ruby generated two additional 20,000 × 20,000 canvases simultaneously in 2 h 48 min 17 s. Both passed restart and disk audits covering 800 million columns combined. The server used a 6 GiB heap and a 240-second tick timeout. Checkpoint writes delayed gameplay.
* Four new guardians spawned inside a monument. All eight controlled exterior samples matched vanilla for block states, biomes, heightmaps and structures. Parallel trials showed differences in some blocks and heightmaps. Identical results across generation schedules are not guaranteed.
* A VM power cut interrupted a live recovery. A full filesystem blocked rollback without altering the region checksum. After space returned, rollback restored the original block.
* The [historical 26.2 replay](https://github.com/trim316/OceanCanvas/actions/runs/51289692215) completed all 62,500 chunks and passed [final restart](https://github.com/trim316/OceanCanvas/actions/runs/51322968307) after a placement backport at checkpoint 409. This is separate from the current native engine.

These tests cover the stated scenarios. Keep stopped backups, especially before legacy migration and terrain replacement.
