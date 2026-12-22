# OceanCanvas V1.20 | Dimension Expansion Forecasts

## V1.20 for Minecraft Java 26.2

[Installable JAR](https://github.com/trim316/OceanCanvas/releases/download/v1.20/oceancanvas-26.2-v253.125.74.0.jar) | [Studio ZIP](https://github.com/trim316/OceanCanvas/releases/download/v1.20/OceanCanvas-Studio-26.2.zip) | [Commands](https://github.com/trim316/OceanCanvas/blob/v1.20/release/v1.20/README.md) | [Evidence](https://github.com/trim316/OceanCanvas/tree/v1.20/release-evidence/v1.20)

Build v253.125.74.0 from b31ab657363030474a33bb738e42bf7e7662bc84. Back up the stopped world, data packs and local references. Replace the old JAR in the client and server mods folders. Use Java 25, Fabric Loader 0.19.3 and Fabric API 0.157.0+26.2. Open **M** or **/ocmap**.

In the dimension you want to expand, choose **Projects > Grow / files**. Enter west, north, east and south additions in blocks. Select **Preview**. Check the new, retained and locked counts, free space and time estimate before choosing **Queue** and confirming. Restart with the same settings. Keep a separate backup.

The exact JAR completed fresh 500, 5,000 and 20,000 block Overworld runs in 21.210, 323.919 and 4,356.812 seconds through the completion receipt. The 20,000 run passed the full 1,562,500-chunk disk audit. Generation can delay server ticks. Avoid competing disk transfers during generation.

### How expansion timing works

Studio and named canvases measure time from generation through the final save, excluding time paused. Only admitted chunks count. A completed sample requires at least 32 admitted chunks and 100 ms. The integer rate is rounded down with a minimum of one chunk per second. Forecast seconds round up. All-retained expansions have zero new chunks. Existing saves without a valid sample show ETA unavailable until a qualifying run finishes.

For a console preview as an operator, replace ruby with your dimension name and use nonnegative distances aligned to 16 blocks.

    /oceancanvas manager workflow dimension ruby expand 0 0 256 256

Review the preview and repeat with its confirmation token only to queue the operation. The optional rate-v1 file under the dimension's oceancanvas-native directory has no authority over saved work, locks or generation settings. Host load, cached chunks and simultaneous jobs can change throughput.

### Recovery and portability from V1.19

Use records archive for unfamiliar compressed SavedData. Searchable records do not automatically activate unknown jobs or policies. For external images, drop a trusted backup folder into Planning. Repair needs an exact matching original. Back up the entire world and client assets separately to preserve full history and player-local media.

### Historical archives

On a completed native world, run the following as an operator. Replace TOKEN with the preview confirmation and Harbor with a search term.

    /oceancanvas manager workflow records archive
    /oceancanvas manager workflow records archive TOKEN
    /oceancanvas manager workflow records archive find Harbor 1
    /oceancanvas manager workflow records archive show 1 1
    /oceancanvas manager workflow records archive history

The command reads compressed .dat compounds directly under data/oceancanvas and dimensions/minecraft/overworld/data/oceancanvas. It labels each source by location and filename, hashes the original, and indexes data fields and list entries in oceancanvas-native/maintenance/archive-v1.jsonl. The normal records index stays separate. The existing edit and restore syntax also works with records archive. Edits apply to working editions. Keep the source files for exact NBT types, metadata and rollback.

Use workspace, stores, migrate and records as documented below to activate supported project, planning and protection data. Review protection before any terrain operation. Archive search alone grants no protection. Unrecognized semantics, other database engines, damaged NBT and arbitrary external file formats require separate conversion. Limits per directory are 512 files, 64 MB per compressed file, 128 MB NBT accounting per file and 8 million characters per row. Use trusted backups and allow space for the index.

### Repairing local references

Open Planning in the relevant dimension. Drop one local folder containing PNG or JPEG originals, ZIP backups or packaged projects. Repeat on other sheets as needed. The client searches up to 16 levels deep, checks SHA-256 against the sheet and rebuilds missing or damaged originals and missing tiles. A replaced cache is retained in a hidden .previous- folder under oceancanvas/planning-assets. Archive paths are never used as output paths. Each archive has a 512 MiB file and decompression budget. Nested archives are skipped.

A re-encoded image has a different identity. Relink it manually if the original bytes are gone. This feature recovers linked images, excluding missing project definitions, unrelated screenshots and arbitrary media. Keep independent backups.

### Earlier commands and validation history



Stop the server and take a full backup. Install the JAR on the client and server with Java 25, Fabric Loader 0.19.3 and Fabric API 0.157.0+26.2. Keep the original seed and generation flags. Use **M** or **/ocmap** to open the manager.

### V1.18 onward | Moving a project between worlds

Open **M → Projects → Grow / files** on the current Timeline frame as an operator. Choose **All plans** for a single package of shared project records and every nonempty managed planning sheet. **All + art** adds the locally available original images, deduplicated by hash. Export from the latest frame. Keep the original world and a stopped backup.

Create matching dimension names in the destination world first. Open Grow / files and drop the .oceanproject file. Review the sheet and record counts, then confirm the merge. Records are appended and project IDs remapped. Conflicting plan IDs or missing target dimensions prevent the merge. Repeating an import can duplicate project records. The existing Export and + Images buttons still package only the current sheet with the shared records.

The package limit is 150,000 JSON characters and 480,000 UTF-8 bytes, plus up to 128 MiB of original image files. A single sheet can contain up to 128 objects and 16 image links within its existing size limit. Export individual sheets if the aggregate exceeds the limit. Packages carry current project metadata, not terrain, region locks, player data, local photos or prior Timeline frames. Use matching V1.18 builds for all-sheet transfers.

### Expanding the current canvas

Visit the intended ocean before opening Grow / files. Check the dimension name and bounds. Enter west, north, east and south additions in blocks. Preview, review the affected chunks and disk forecast, then queue and confirm. The preview expires after two minutes and cannot be confirmed from a different dimension. Stop cleanly and restart with the original options. Secondary dimensions show an unavailable ETA when they lack their own throughput estimate. The Overworld retains its measured estimate.

### Generation and recovery

Sculk placement now treats a probe into a managed canvas beyond Minecraft's writable generation neighborhood as a solid, dry boundary. It avoids accessing the unavailable chunk and places no barrier blocks. A controlled Minecraft regression produced 14 unsafe reads on each of two V1.17 runs and zero on V1.18. Normal in-range reads remained available.

Two simultaneous 20,000-square canvases reached COMPLETE in 10,207.618 seconds including two application interruptions. The generator used the same boundary guard throughout and logged zero unsafe terrain reads. The first build preceded the project transfer changes. The final build adds atomic file replacement after the second interruption exposed truncated vanilla ticket and raid metadata. This elapsed time covers the interrupted generation test, not a fresh benchmark of the final binary. See the evidence for exact hashes, fault tests and restart checks.

For native saves, raid, chunk-ticket and OceanCanvas planning files are written to a temporary sibling, flushed and atomically replaced. Keep a full stopped backup on a filesystem supporting atomic replacement. The safeguard does not restore an already damaged file or make the entire Minecraft save a single transaction. Check logs and restore from a known good backup if Minecraft reports unreadable saved data.

### Planning and Blueprint

Use the same JAR on the client and server. Back up all dimension folders, data packs and oceancanvas-native before upgrading. Open Planning while standing in the Overworld, Studio or a named OceanCanvas dimension. Each dimension stores its own vectors and reference layers. Enable Blueprint to display the active sheet. Changing dimensions clears the old overlay and requests the destination sheet. Save edits before traveling. Local reference image files must be present on each client.

Project records share one Timeline. A single-sheet package includes the current dimension's sheet if available. Import that package while visiting the matching dimension. Legacy sheets without a dimension belong to the Overworld. A package does not create missing dimensions, copy external image files or bundle the terrain. Use matching releases and avoid downgrading after edits.

### Upgrading historical plans and projects

Work on a copy first. Preview a change and repeat the command with the returned confirmation token after reviewing it.

```
/oceancanvas manager workflow migrate
/oceancanvas manager workflow studio migrate
/oceancanvas manager workflow dimension ruby migrate
/oceancanvas manager workflow workspace
/oceancanvas manager workflow workspace links
/oceancanvas manager workflow workspace task 1 2
```

Choose the first, second or third command for the target plan. Migration archives the previous sheet and normalizes supported identifiers. Use workspace for a first import, or workspace links for an already imported workspace with its original archive. The importer accepts compound and packed Atlas routes. Historical phases, milestones and blockers become project checklist entries. The last command reads row 2 of record 1. Substitute an existing ID and row, then append done or open to preview a status update. IDs in descriptions remain historical references. A checklist change does not run a legacy workflow. Unknown formats, absent archives and corrupt links cannot be reconstructed.

### Earlier V1.17 two-canvas measurement

The V1.17 release JAR generated Studio and Ruby concurrently at 20,000 × 20,000 blocks each in **2 h 36 min 53 s combined** on one dedicated server with a completed Overworld. Both jobs began from empty target dimensions. The time includes checkpoints and ends when both reported COMPLETE, before the manual flush, shutdown and audits. The run used Java 25, a 6 GiB heap, 10 active processors, view and simulation distances of 2, the overnight profile, vegetation enabled and max-tick-time=240000. Peak logged delay was 46.953 seconds. Allow extra storage for stopped backups and plan for server pauses.

Create the additional ocean with `/oceancanvas manager workflow create ruby 20000`, confirm, then restart with the Studio pack in place and a 20,000-block starting canvas. Start each pregen using the commands below, confirming each preview independently. Use status in place of pregen to check progress.

```
/oceancanvas manager workflow studio pregen
/oceancanvas manager workflow dimension ruby pregen
```

In V1.17 the secondary jobs shared a queue budget and save more frequently when running together. Minecraft's template palette uses a concurrent cache to avoid a crash observed during parallel structure generation. The run logged 81 unsafe terrain reads by the sculk feature. All five implicated in-canvas coordinates passed block-by-block checks in both dimensions. The sixth coordinate lies outside the canvas. This test covers two concurrent jobs with no players, retained positions or region locks. Additional concurrent jobs, arbitrary third-party dimensions and different host performance remain outside that measurement.

## Use Atlas across oceans

Visit the target canvas and open Projects. Atlas displays that canvas's region map, markers and local visits. Project tasks share one Timeline across dimensions. Existing entries default to the Overworld. **Here** uses your current managed dimension. Visit a record's dimension before capturing or viewing its photos.

Operators can preview scans of loaded chunks with the following commands. Replace ruby with your canvas name and 2 2 with the center chunk coordinates. The final number is the radius in chunks (0 to 32). Repeat with the returned token to add entries.

```
/oceancanvas manager workflow dimension ruby atlas 2 2 0
/oceancanvas manager workflow dimension ruby catalog 2 2 0
/oceancanvas manager workflow studio atlas 0 0 1
```

Atlas adds biome and landform samples and valid structure starts. Catalog adds starts only. Repeated scans skip existing entries for that dimension. Each dimension can promote its own built plans. Scans require a healthy completed Overworld and an idle or completed target canvas. Terrain samples include player construction.

Map exports draw markers for the selected frame's dimension. The accompanying projects.json and project packages contain shared project records from all dimensions. Review those files before sharing. The Timeline checks region changes every 6,000 ticks for dimensions represented in the 32 retained frames. Create a project snapshot or add a bookmark to establish a baseline. Timeline restore affects project records only. Back up before upgrading and avoid downgrading after saving dimension-aware records.

## Historical maximum-scale results

The earlier V1.15 Studio benchmark reached COMPLETE in 4,450 seconds (1 h 14 min 10 s) for 20,000 × 20,000 blocks. The timer includes periodic checkpoints and ends before the final manual flush and shutdown. The server used a 5 GiB heap, 10 active processors, view and simulation distances of 2, and max-tick-time=120000. The largest logged delay was 72.45 seconds. Plan downtime, keep the watchdog enabled and allow for long saves. A 60-second timeout may interrupt this workload.

This measurement used an earlier V1.15 binary with the same Studio tick method, no folder policies and a completed Overworld. The V1.15 release JAR reopened a copy of that world. See the linked evidence for hashes and coverage. The original Overworld measurements remain 222.127 seconds for 4,000 square and 4,148.236 seconds for 20,000 square.

## Independent ocean dimensions

As an operator, preview `/oceancanvas manager workflow create ruby 128`. Review the name and width, repeat the command with the returned token appended, then stop cleanly and restart. Keep every generated ZIP in the world's datapacks folder and include it in backups. Use a new name for each additional dimension. Names start with a lowercase letter and contain up to 32 lowercase letters, digits or underscores. Widths are even, from 32 through 20,000 blocks. Each new dimension consumes memory, disk and server time.

```
/oceancanvas manager workflow dimensions
/oceancanvas manager workflow dimension ruby status
/oceancanvas manager workflow dimension ruby pregen
/execute in oceancanvas:canvas_ruby run tp @s 0 80 0
```

Wait for COMPLETE and use spectator mode before teleporting. In **M → Generation → Studio dimension**, enter ruby in the name field or leave it empty for Studio. The Studio operations below also accept `dimension ruby` in place of `studio`. Use matching dimension names in recovery backups. These commands create OceanCanvas dimensions. They leave existing mod dimensions, the Nether and the End alone.

## Region inheritance

Use the following commands in order, confirming each change with the server's token. Coordinates are region indices (512 blocks per side).

```
/oceancanvas manager workflow dimension ruby zone -1 -1 Bay/Dock
/oceancanvas manager workflow dimension ruby policy Bay both
/oceancanvas manager workflow dimension ruby explain -1 -1
```

Choose protect, quiet, both or clear. Protection creates a lock. Quiet suppresses future managed ocean structures intersecting the zone and leaves existing structures intact. Child folders inherit each flag, so a weaker child rule cannot bypass a parent. Clear the relevant policy before explicitly unlocking a region. Clearing a rule leaves existing locks in place. Use the same commands with studio for Studio or omit dimension and name for the Overworld.

## Historical projects

Back up the stopped save first. Use `/oceancanvas manager workflow workspace` for a first import, or append `links` to recover missing task details on a previously imported save. Review the preview before confirming. Inspect with `/oceancanvas manager workflow workspace task 2`. Append a one-based row number to inspect a checklist entry, then done or open to preview a change. The importer retains supported parent, phase, plan and region references, priorities, weights and checklist state. References alone cannot recreate missing objects or files. Unknown schemas remain unsupported.

To reconnect missing images, drop a directory containing the original PNG or JPEG files onto Planning. The client looks for matching hashes locally up to five levels deep. It does not upload your folder.

## Studio controls

Studio is an optional second ocean with its own pregen job, bounds, protected regions and recovery targets. Keep the V1.13 Studio ZIP if already installed. Otherwise follow the data pack instructions below. The original Overworld commands keep targeting the Overworld.

Open **M → Generation → Studio dimension** as an operator. Enter arguments in the box, choose the action, review the server response and click **Confirm action** where required. Use **status** to refresh. For the full command syntax, prefix each line below with `/oceancanvas manager workflow studio `. In the server console, omit the slash.

```
status
locks
protect -1 -1
unlock -1 -1
pregen
pause
resume
expand 0 0 390 390
recover source 3 3 3 3
transfer source 3 3 3 3
entities source 3 3 3 3
```

For protect, unlock, expand, pregen and recovery commands, first preview without a token. Repeat with a space and the returned confirmation token. Review current status before starting a new operation.

* **Protection** uses region X Z, each 512 blocks wide. Floor-divide negative coordinates. Protection skips management work and blocks recovery. It does not prevent players from building, exploring or loading neighbors.
* **Pregen** walks Studio independently and adjusts concurrency with tick time. Progress includes skipped positions. Pause drains tickets and saves. Wait for PAUSED before shutting down. Resume continues a paused job. An interrupted running job retries from its last saved checkpoint. Unexpected storage or lighting failures stop the job. Inspect logs and backups before restarting.
* **Expansion** uses west, north, east, south distances in blocks. The example takes a 500 square to 890 square. Changed edges must align to chunk boundaries and stay within ±10,000. Confirmation schedules a restart. Stop cleanly and restart with the original creation flags. The startup scan excludes saved chunks, including partially generated neighbors, and locked expansion positions. Retained terrain can form gaps. Unlocking later does not erase these exclusions. Wait for COMPLETE before recovery.
* **Recovery** uses inclusive chunk coordinates and a whole-world backup named `oceancanvas-donors/source.zip`. Load the destination in Studio. Work on a copy. Use recover for terrain with supported structures, containers and scheduled ticks, transfer for simple terrain, and entities separately for mobile entities. Move players away, close menus, and respect complete group boundaries. These operations require a healthy completed Overworld because Minecraft saves the whole server. The journal targets Studio files only. The existing inventory command applies to the player across dimensions.

Keep the full world together, including `oceancanvas-native/studio`, `dimensions/oceancanvas/studio`, the maintenance journals and data pack. Do not remove the pack or downgrade an expanded save. Jobs share server resources. Avoid running both dimensions at once on a constrained host.

## Atlas additions

Run `/oceancanvas manager workflow atlas 0 0 1` to preview bookmarks around Overworld chunk 0 0 with a one-chunk radius. Repeat with the returned token. This samples loaded biomes, terrain relief, structure starts and the first point of plans marked Built. Results use the project book and Timeline. Heights may reflect construction. The scan skips unloaded chunks. Use a smaller radius if the project book is near its capacity.

### Bring back secondary prerequisites

Fresh workspace imports include every distinct task dependency. If you imported your workspace before V1.13, run the following on a copy first.

```
/oceancanvas manager workflow workspace links
/oceancanvas manager workflow workspace links TOKEN
```

Replace TOKEN with the preview value. This reads the original workspace archive named in maintenance/workspace.done, merges missing dependencies, and appends a Timeline frame. Keep the original archive with its ID map. Review links you deliberately removed before confirming. A missing task, cycle or inconsistent completion state prevents the update. Running the preview again should report no missing links.

In Projects, enter the parent ID followed by one or more prerequisite IDs separated by spaces. For example, `1 3 7` assigns project 1 and requires both 3 and 7. Use `0 0` for no links. Existing books load with an empty list of additional prerequisites. Do not open edited books with an older build.

### Courtyards, islands and catchments

In Planning, use Tools to choose Add, Subtract or Intersect. Enter another saved closed area's unique name. Use Study settings and **Polygon op**. Single contours edit the draft. Multiple parts require a second click to save new paths as a group. Save the original first if you want to keep an unsaved draft. Holes stay open between parts. Parts have ordinary shared edges and can be edited separately. Curves and vertical profiles are cleared on new parts. Coordinates round to blocks. Check narrow features after rounding. The path, sheet and message limits still apply.

Cycle the analysis layer to **Pond depth**, **Spill flow** or **Watersheds**. The solver fills depressions to their lowest spill elevation and routes contributing cells to outlets. Depth colors saturate at 15 blocks. The flow threshold uses the band control. Unloaded neighbors and the view edges drain freely. Pan and zoom change the sample grid. These are planning estimates. No water blocks change.

### Optional second ocean

Download [OceanCanvas-Studio-26.2.zip](https://github.com/trim316/OceanCanvas/releases/download/v1.14/OceanCanvas-Studio-26.2.zip). Place it unopened in the stopped native world's `datapacks` directory. Restart with OceanCanvas enabled. Check `/datapack list enabled`. Keep the data pack installed with the save and include it in backups. Use a fresh dimension ID. Avoid conflicts with any existing pack defining oceancanvas:studio.

An operator can visit in spectator mode. Record your return location first.

```
/gamemode spectator
/execute in oceancanvas:studio run tp @s 0 100 0
/execute in minecraft:overworld run tp @s 0 100 0
```

Move to a safe landing before changing game mode. Studio generates as you travel. It uses the initial canvas size and world seed, with separate saved chunks and vanilla exterior. Nether and End generation stay unchanged. Use the Studio controls above for Studio-specific operations.

### Measured scope

The V1.0 production measurements were 222.127 seconds for 4,000 square and 4,148.236 seconds for 20,000 square. These are historical Overworld results. V1.14 was tested on disposable 500-block worlds. See the release evidence for the exact tests.

### Upgrading V1.0 through V1.13

Stop the server, back up the whole world, and replace the old JAR on both sides. Keep the original startup options and world folder. The manager protocol changed. Existing region locks and generation receipts carry forward. Named zones use the V1.1 file, oceancanvas-native/zones.regions. Keep this file with the world. Older versions ignore zone names. Do not downgrade an active save or mix client versions.

[Minecraft recovery test](https://github.com/trim316/OceanCanvas/actions/runs/50303138112) passed on the released binary. After a virtual power cut immediately before commit, a full filesystem blocked rollback without changing the target region. Once space was available, Minecraft restored five files and verified the original stone block. Physical host outages and drive loss are untested.

## Legacy records and journals

Use Minecraft Java 26.2, Java 25, Fabric Loader 0.19.3 and Fabric API 0.157.0+26.2. Stop the server and make a separate full backup before upgrading. Keep the world, startup settings and seed. Use matching client and server JARs.

### Recovery

The terrain transfer, entity and inventory commands below now write two verified copies of each before-image and the manifest. Budget room for both copies plus the largest file for rollback and at least 2 GB of headroom. The copies share a filesystem. Keep an independent backup on another device. There is no automatic pruning.

On interrupted startup, leave txn-* intact. Check for **OC rolled back interrupted recovery** and verify the area before retrying the command with a fresh preview. If startup refuses, keep the server stopped. Free space elsewhere or close the process holding the file, then restart. If neither backup verifies or the marker is invalid, restore a complete known-good offline backup into a separate directory. Never delete an armed marker to force startup.

V1.11 single-copy journals can still be read. File flushes precede commit. Directory flushes are also requested on Linux. Windows Java does not provide equivalent directory guarantees. A lost disk, filesystem damage to both copies, external .mcc chunks and unrelated game state are outside this recovery guarantee.

### Working with legacy data

Use the records conversion below once. Then run these as an operator. Row numbers start at 1. Every edit or restore needs a preview followed by the same command with its token appended.

```
/oceancanvas manager workflow records find Jetty
/oceancanvas manager workflow records show 1 1
/oceancanvas manager workflow records edit 1 /stops/0/title Pier
/oceancanvas manager workflow records history
/oceancanvas manager workflow records restore 0
```

Use your own row and path. The syntax for show is ROW [PAGE [EDITION]]. Paths start under data, use zero-based array indexes and / for a scalar root. Use a single token for the new value, with JSON quotes and escaped spaces such as "East\u0020Pier" for text. Keep the scalar type. Each change stores a complete JSONL edition under oceancanvas-native/maintenance/editions-<conversion hash>. Edition 0 is the converted original. Restore creates another edition. Search reads the latest edition for this conversion. Copy the numbered file for export. Treat it as private.

Editing a record does not change the original NBT, alter live locks, revive scheduled jobs or synchronize raw and decoded rows. Use native manager commands for active projects. Different conversion contents start a separate history.

## Recovery commands

Use Minecraft Java 26.2, Java 25, Fabric Loader 0.19.3 and Fabric API 0.157.0+26.2 on the client and dedicated server. Install one matching OceanCanvas JAR per mods folder. Press M to open the manager. Generation flags go on the server only. See Installation below.

**Make a full independent backup of the stopped server and test on a copy.** Use only a trusted WorldArchive backup of the same world with matching creation and expansion receipts. Put the donor ZIP under oceancanvas-donors in the server working directory. Keep the server private and other activity paused during recovery. Keep the same server flags and mod version through any restart.

### Large live selections

The fixed 16-chunk ceiling has been removed from transfer and recover. The tested selection covered 25 chunks. Select inclusive chunk coordinates inside the canvas. Preload the chunks and include complete structure and container groups. Select a smaller area if the heap check refuses the batch. Extremely large selections can stall the server, exhaust memory or trigger the watchdog. For whole-world work use stopped-copy recovery. This is separate from the live small block repair command.

### Entity and inventory recovery

These commands are separate so that restoring terrain cannot silently replace a player inventory. Each first previews the operation. Check the source, selection and count, then repeat the same command with its printed confirmation appended. Use the server console without a leading slash or chat as an operator.

```text
/oceancanvas manager workflow entities source 3 3 3 3
/oceancanvas manager workflow inventory source PLAYER_UUID
```

The first command restores saved Overworld entities whose home chunks are in the rectangle from source.zip. Load the destination first and keep it clear. Existing entities are preserved. Conflicting UUIDs, incomplete passenger groups, protected areas or unloaded destinations can prevent the whole import. The duplicate check reads entity regions across dimensions and may pause the server. No relocation, safe landing or cross-world import is performed. Restore terrain first. External relationships such as leashes may depend on entities outside the selection.

Replace PLAYER_UUID with the connected player's UUID including hyphens. The player must be alive with all menus closed and no carried cursor stack. This replaces the main inventory, equipped items including offhand, and Ender chest from the same UUID's saved data. The displayed stack count covers inventory and Ender slots. Equipment is also replaced. Position, XP and game mode stay current. Items removed since the snapshot can reappear. Coordinate with the player and verify contents before returning the server to use.

### Restart after an interrupted operation

Transfer, recover, entities and inventory flush a before-image under oceancanvas-native/maintenance/txn-* before writing. A forced JVM exit before the commit marker triggers restoration of the affected files at next startup. Wait for the rollback log and verify the world before previewing again. An operation that never began has no marker. Committed operations are retained. A server failure during a write may stop the server deliberately to let startup restore the files.

Keep the complete txn directory, including the marker, manifest and backups, with the world. Never remove an armed transaction. If checksum verification fails, keep the server stopped and use your independent backup. Before-images contain sensitive data, take additional space and remain on disk. Recovery rewinds affected region files as a unit, including other chunks sharing them. This does not cover disk loss, arbitrary power failures, unrelated mods, external writes, all dimensions as one transaction, the smaller live command or metadata imports.

### Legacy database conversion

```text
/oceancanvas manager workflow records
/oceancanvas manager workflow records find harbor 1
```

Preview records and repeat with the confirmation to rebuild maintenance/records-v1.jsonl. Each line contains a store, collection, ordinal and data. Search the generated file with find, one search term and an optional page number. Search returns three abbreviated matches per page. Protect this file like a world backup.

The converter reads the 16 recognized Overworld stores. It decodes historical packed records using the original Java data types and preserves raw source fields as JSON for inspection. It applies conservative whole-region locks for recognized protected builds. The source databases remain separate. Use workspace, stores and migrate below to populate editable project and planning views. Evidence, pipeline history and legacy-only fields are searchable records. They do not recreate retired automation or external assets. Unsupported formats require the original software. Run on a completed native world.

## V1.10 recovery and workspace import

Install on both client and dedicated server with Java 25, Fabric Loader 0.19.3 and Fabric API 0.157.0+26.2. Keep the original generation settings and seed. **Back up your stopped world independently and test on a copy first.** Keep the server private during recovery. Open M for the manager. The following commands require operator permission on a completed native Overworld.

### Recover complete structures, inventories and scheduled ticks

Use the sibling backup preparation instructions under V1.9 below. To recover a damaged structure, choose a trusted backup from before the damage. Copy that archive to oceancanvas-donors/source.zip under the server working directory. The example uses chunk coordinates, including both endpoints.

```text
/oceancanvas manager workflow recover source -6 0 -6 1
```

Preview the selection and append the printed confirmation to the same command. Confirm only after reviewing the source and all selected chunks. **This overwrites blocks, biomes, structure starts and references, block entities including inventories, and pending block and fluid ticks.** The selected contents are replaced. Items removed since the backup can reappear. Secure the backup as carefully as a live world. Never use third-party archives.

Select loaded full chunks within available heap. Include both sides of any double chest and the entire bounding rectangle of every structure in the source and destination. Close menus. Remove players and mobs from the target without deleting them. If the group will not fit, use offline whole-save recovery. Existing protection and expansion exclusions still apply. The transfer uses Minecraft's scheduler with the archived relative delays and priorities. Do not expect identical ordering for simultaneous events. Use the separate V1.14 commands for player inventory and mobile entities. Global game events are outside this command. Use a full stopped backup for those.

Wait for Terrain transfer saved, stop cleanly and inspect the recovered copy. A large operation may temporarily pause ticks. Use the V1.14 rollback instructions above if interrupted.

### Import the legacy workspace

```text
/oceancanvas manager workflow workspace
```

Preview and repeat with the confirmation. This is separate from stores and migrate below. Use each importer only for its own files. The workspace command reads Overworld workspace_data, atlas_routes and plan_library from the compatible save. It brings projects, tasks, journal entries, viewpoints, Atlas features, scenario notes, next-session items, route stops, plan bookmarks and terrain asset descriptions into the project timeline. The current project, project parents, task project and all supported task dependencies carry over. Inspect before committing. The project book supports 128 items and bounded text. Long titles and notes are shortened. Unsupported links, future workspace or library schemas and oversize books can block import.

The archive under oceancanvas-native/maintenance retains original files, the previous project book if present and an ID map. It also preserves historical evidence, stewardship, pipeline, planning artifact, snapshot, program and boundary-canary stores when present. These auxiliary stores are archival only. Nested task semantics, view presets and external image files are not fully converted. Retain the original save and image assets.

### Planning

In Study → Scale lab enter a percentage, preview, then Apply scale to change the draft. In Tools → Study settings choose Check geometry to count self-crossings before saving. For area operations select Add, Subtract or Intersect in Tools and enter the second shape's name under Study settings. Inspect the rounded result before saving. Results must fit a single simple outline.

## V1.9 terrain-only transfer and legacy projects

**Back up the stopped world first. Test on a copy.** Install the same JAR on server and client. Use Java 25, Fabric Loader 0.19.3 and Fabric API 0.157.0+26.2. Keep the original server generation flags. The operator commands below require a completed native world.

### Transfer full terrain while the destination is online

This transfers every block layer from Y -64 through 319 and all biome samples at matching chunk coordinates. The source must be a trusted, stopped sibling of this exact world with matching creation and expansion receipts. A different world with the same seed will fail.

1. Use WorldArchive backup on a clean stopped world. Preserve this backup independently.
2. For vanilla terrain, run the ChunkJob instructions below on that backup to create a separate copy with the desired chunks restored. Complete generation on a separate server and shut it down. For a return to canvas, use the backup taken before restoration or prepare a rewipe copy.
3. Make a WorldArchive backup of the source. Place it in the destination server working directory under oceancanvas-donors/source.zip. Never use an untrusted archive. Keep the server private during the transfer.
4. Load the destination chunks and move players and mobs out of the selection. Preview from the Overworld or server console. This example selects chunk X 3 through 4 and Z 3 through 4 inclusive.

```text
/oceancanvas manager workflow transfer source 3 3 4 4
```

5. Check the affected count. Append the confirmation from the preview to the same command. **All terrain edits in the selected columns will be overwritten.** Wait for Terrain transfer saved. Stop and inspect the copy before wider use.

Work in rectangles of loaded full chunks. A server tick may pause during preview, transfer and save. Protected and excluded targets, entities in the destination, block entities, structure metadata and missing sections can prevent transfer. This copies block states and biomes. The transfer command omits entity records, scheduled ticks, structure starts and loot inventories. Use recover above for block entities, ticks and structures. Simulation can subsequently change terrain. Use offline recovery for those cases. See the V1.14 restart instructions for automatic rollback and the limits of its coverage.

### Migrate historical project and terrain data

Use the existing migrate command below for planning data. For older Overworld project_data and terrain_state SavedData already present in a compatible native world, preview separately.

```text
/oceancanvas manager workflow stores
```

Append the preview confirmation after checking counts. The importer saves a ZIP of the original stores and existing project book under maintenance, converts region names, stages and notes to projects, milestones to journal entries and the active project when matched. Historical projects without positions use 0 63 0. Terrain entries are persisted in the current run format. Regions containing legacy vanilla or modified chunks receive conservative whole-region locks. Review these in the manager. Templates and benchmarks remain in their source store. The importer runs once per world and honors the project book limits. Keep the full server backup as well. This cannot convert arbitrary databases or install a native generator into an unrelated save.

### Catalog and planning

```text
/oceancanvas manager workflow catalog -6 0 8
```

Enter a center in chunks and a radius from 0 to 32. This previews saved structure starts in already loaded chunks. Repeat with the confirmation to add bookmarks to the project timeline. Unchanged bookmark notes prevent duplicate entries. Unloaded chunks are skipped.

In Planning, Study → Scale lab → Apply scale commits the gold preview to the draft. Inspect before saving. Tools → Study settings → Check geometry reports crossing and zero-length segments. Polygon operations reject self-intersecting contours. The registration lens and polygon union were exercised in the Minecraft client.

## V1.8 tools retained

Install the same JAR and Fabric API on the client and dedicated server. **Make a full independent backup with the server stopped before upgrading, migrating records or repairing terrain.** Test on a copy first. Keep the original seed, canvas size and server flags. Use the operator commands below on a completed native world. Console commands omit the initial slash.

### Schedule maintenance

```text
/oceancanvas manager workflow add evening 30 1440 both
/oceancanvas manager workflow add check 0 0 health
/oceancanvas manager workflow list
/oceancanvas manager workflow cancel evening
```

Give a unique name, delay in minutes, repeat interval in minutes and action. Zero interval runs once. Actions are save, health and both (save followed by health). Up to 64 schedules are stored in oceancanvas-native/maintenance. The due time is Unix milliseconds. Overdue jobs run when the completed world is online. The next interval starts on completion. Active scans finish before other jobs start. A crash can replay the current job. Check NAME.log for counts and outcomes. A save can stall ticks. Health checks sample loaded chunks only and count skipped positions separately. Schedules cannot silently overwrite terrain.

### Live canvas replacement

```text
/oceancanvas manager workflow live 52 80 52 52 80 52
```

Use inclusive block coordinates X Y Z endX endY endZ, ordered low to high. The example resets one block above sea level to air. Preview first and inspect the coordinates. Append the returned confirmation to repeat the command and replace the blocks. This removes player edits and vegetation within the selection. It sets the flat bedrock, stone, sand, water and air profile. It can affect nearby simulation. A log of changed states is kept under maintenance. The log is not a rollback snapshot.

Choose at most 4,096 blocks inside a single loaded native interior chunk. Keep entities away. Protected, excluded and vanilla chunks, chunks with block entities or structure metadata and unsafe blocks can be refused. For whole chunks, biomes, entities, structures and genuine seed regeneration use the stopped-copy workflow below. Live repair has no crash-atomic guarantee.

### Planning data upgrade

```text
/oceancanvas manager workflow migrate
```

Preview the loaded legacy planning records and repeat with the printed confirmation. This converts schema 1 planning data and legacy IDs, remaps parent links, gives zero-width paths a width of one and validates paths and references before committing. It archives the decoded planning sheet in maintenance/legacy-*.json. Keep the full backup including original image assets. Newer or incompatible records are refused. Other historical project databases, terrain ledgers and cross-database links are outside this converter.

### Planning tools

Open M → Planning → Study → Scale lab. Enter 150 and select Preview scale % for a temporary 1.5× outline and a distance, walking-time and area estimate. Enter 24 for a 24-block cursor square or a draft reference square at map center. Save the draft to share it. Image registration shows a 4× lens around the pointer when picking source pixels.

## V1.7 tools retained

### Solid previews and polygon editing

Open Planning with M and select a closed area such as an island. Enter two heights such as `65 96` in Tools, press **Y / Solid**, save and enable Blueprint. The translucent walls and caps preview the volume without placing blocks. Use simple polygons without self-intersections. Complex shapes that exceed the frame budget fall back to guides. Clear guide settings to remove the range.

For a polygon operation, select Add, Subtract or Intersect in Tools, enter the other saved area's unique name, then use Study settings → Polygon op. Inspect before saving. Coordinates round to blocks. Empty results are refused. Use Undo to revert a single draft. Multi-part results are saved together after confirmation.

### Structure settings for new servers

Without a rules file the existing grids remain the default. For custom placement add `-Doceancanvas.structureRules=rules.txt` before `-jar` at creation. Keep these settings with the world. Once stored, the external file option may be omitted. Never edit the saved rules or their ID. A custom file lists all allowed types. Omitted types are disabled in the direct terrain interior. The server's structures setting and original disable switches still apply.

```text
cold 8 5 12345 100 -625 -625 625 625
cold 8 5 12345 0 0 -625 625 625
ship 8 5 893 100 0 -625 625 625
```

Each row gives type, spacing in chunks (8–1024), separation (5 to spacing minus one), nonnegative salt, percent chance (0–100), then inclusive minX minZ maxX maxZ in chunks. Types are monument, ship, cold, warm and portal. Keep the same grid and salt across rows of one type. The last matching rectangle sets chance. Zero excludes the footprint. Earlier types take priority within five chunks. These are candidate rules. Generation conditions may leave a zone empty. The example's dense grid is intended for testing.

### Copy-only automated recovery

Stop the server. Use the WorldArchive backup instructions below. Keep the original world and a current independent backup. Prepare a UTF-8 file called plan.txt with one or more inclusive chunk rectangles. Divide block coordinates by 16 and round down. A single chunk repeats its coordinates. Later lines override overlaps. This example regenerates four chunks from the seed and returns two others to canvas terrain.

```text
vanilla 3 3 4 4
rewipe -2 -5 -1 -5
```

```sh
java -cp mods/oceancanvas-26.2-v253.125.72.0.jar net.oceancanvas.v2.ChunkJob trusted.zip NewCopy plan.txt
```

**All selected edits, inventories, POIs and entities in the copy are at risk.** Check the plan and count. Repeat with the printed confirmation appended. The tool checks locks, completed receipts, expansion targets and recorded structure references in an eight-chunk halo. Missing surrounding data, protected terrain, external chunks and partial canvas chunks can prevent recovery. Existing references cannot predict new structure starts or guarantee seamless edges.

Start NewCopy on an isolated server with the original options. Never start a .partial folder. The persisted selection drives automatic generation, lighting and heightmap checks, save and a workflow report in oceancanvas-native. Wait for OC finished COMPLETE, stop cleanly and inspect before use. A pending selection is read again at restart. On failure keep the original backup. Retain all policy files. For later replacements on this copy use ChunkJob, including for whole regions. Never downgrade. This workflow is a confirmed batch. It does not schedule unrelated tasks or replace terrain live.

## Installation

Use a fresh dedicated server directory with Java 25, Fabric Loader 0.19.3 and Fabric API 0.157.0+26.2. Install the API and oceancanvas-26.2-v253.125.72.0.jar in mods. The mod identifies itself as 26.2-v253.125.72.0. No map mod is needed. Review the Minecraft EULA. Reserve at least 12 GB plus space for copies.

For the in-game screen, install the same JAR and Fabric API on the Minecraft client. Only the server gets the generation options. Keep one OceanCanvas JAR per mods folder. This guide uses a local dedicated server. Connect to 127.0.0.1 from the same machine after generation. The example binds to loopback and uses a creative world.

Use an unused level name in server.properties. Keep the server private until generation completes.

```properties
level-name=Canvas
level-seed=4182026
level-type=minecraft:normal
generate-structures=true
gamemode=creative
pause-when-empty-seconds=-1
server-ip=127.0.0.1
simulation-distance=2
view-distance=2
```

Launch from the server directory with your Fabric launcher filename.

```shell
java -Xmx5G -XX:ActiveProcessorCount=10 -XX:G1PeriodicGCInterval=3000 "-Doceancanvas.newSize=20000" "-Doceancanvas.profile=overnight" "-Doceancanvas.vegetation=true" -jar fabric-server-launch.jar nogui
```

Choose an even width from 32 through 20000 before creation. The square is centered at zero. The floor ends at Y 40 and water at 62. Keep the seed, width, vegetation and structure rules identical on restart. Vegetation defaults off. The oceancanvas.monuments and oceancanvas.shipwrecks properties default on. Without newSize the mod stays idle. Leave oceancanvas.production unset. The separate historical postprocessor stalled in lighting tests.

Use /oceancanvas status, /oceancanvas pause and /oceancanvas resume. Omit the slash in the server console. Pausing drains active work and resets on restart. Wait for OC finished COMPLETE before building. Use stop and wait for shutdown. After interruption restart with the same settings. Retain creation.intent and creation.saved. Back up the entire stopped world before upgrades or repairs.

## Expand a completed Overworld

**Back up the stopped server first.** Test on a copy. Keep the original seed, newSize and startup settings even after expansion. Keep one matching V1.14 JAR on each side. The manager and project channels changed in V1.6. Keep all files under oceancanvas-native with the world, including expand-N.txt and expansion-N directories. Never downgrade an expanded world.

1. Start the server and wait for COMPLETE. An operator opens **M → Projects → Grow / files**. Use the current frame. Return to Present on the Timeline if necessary.
2. Enter four distances in blocks, separated by spaces, in west, north, east, south order. For a 500-block square, `0 0 390 0` grows east to X 640 exclusive. The new rectangle is 890 by 500. Blue shows the old bounds and green the proposed addition. Coordinates run from -10,000 through 9,999. New edges must be multiples of 16 and the change must add chunks. Shrinking is disabled.
3. Select **Preview**. New counts absent eligible chunks. Old counts chunks in the previous rectangle. Saved includes existing region, entity or point-of-interest entries, even partially generated chunks. Locked counts intersections in protected regions before saved chunks are counted. Time uses the last local generation rate if available. Disk estimates allow 8 KiB per new chunk. Allow extra space for backups, neighboring chunks and saves beyond the 2 GB reserve. Scanning region headers can pause a busy server.
4. Select **Queue** and **Confirm** once. Stop cleanly and restart with the same original launch options. The server scans again before admitting new chunks. Keep players out until `/oceancanvas status` reports COMPLETE. Use pause and resume as for creation. The new receipt and target mask support resuming interrupted generation. Back up again after a clean stop. To undo expansion use the complete pre-expansion backup.

Expansion **preserves previously saved terrain**. Vanilla strips or gaps can remain along old edges, around exploration and in protected areas. A region may mix ocean and preserved terrain. The preview shows bounds and counts, not a guarantee that every block becomes ocean. Minecraft may generate neighbors for lighting. Region replacement commands remain limited to full regions of the original square. Complete any pending region job before expansion.

## Transfer a project

In **Grow / files**, choose **Export** for JSON or **+ Images** for an archive with the original PNG or JPEG files. Find the file under the client game folder in `oceancanvas/packages`. The .oceanproject extension covers both formats. Image archives accept up to 128 MiB of originals. Relink missing originals before packing. Image bytes are processed locally. Review names, notes and coordinates before sharing. Export the current frame for a consistent project and plan. A historical export pairs that frame's records with the current plan.

- **PROJECT + PLAN** includes shared project records, links, planning paths and reference image registrations. **RECORDS ONLY** appears if the planning schema is unsupported or the sheet exceeds 120,000 characters. Combined metadata allows 150,000 characters and 480,000 UTF-8 bytes. Reduce the data if export fails.
- On the destination, back up the world first. As an operator, drop one file onto **Grow / files**, review counts, then select **Merge** and **Confirm merge**. Existing project records stay in place. Imported records receive fresh IDs with links remapped. Repeating a merge duplicates project records. Existing identical paths and reference layers are reused. Conflicting planning IDs reject the import.
- Reopen Planning to refresh. For JSON packages copy the original images separately and drop them there to relink. Both formats omit terrain, region rules, zone assignments, expansion jobs, backups and Timeline history. The Timeline restores project records only. A full backup is needed to roll back both records and plans. Project JSON and Minecraft planning data save separately, so stop cleanly after importing.

## Maximum expansion and recovery

A second expansion on a disposable 890 by 500 parent used `9750 9750 9360 9750` to reach 20,000 by 20,000. Of 1,562,500 positions, 1,792 were inside the previous bounds, 512 were locked, 2,328 were already saved and 1,557,868 were eligible. The test JVM was forcibly stopped after 5,120 verified targets. A restart with unchanged settings rechecked the same target set and completed in 1h 11m 21s including save. First start to successful save took about 1h 12m 15s including the interruption.

The audit checked all 1,557,868 new targets. The release JAR reopened a copy with 1,559,212 managed chunks complete, inclusive of the earlier 1,344. The scale build preceded UI and archive rule changes. The scheduler and expansion engine match the release byte for byte. See the linked evidence for exact hashes. Operating-system power loss and disk corruption remain untested.

After a crash keep the original launch options and every receipt, target file and expansion request. Restart normally. Do not create another request, delete receipts or change locks during recovery. If admission refuses the world, keep the original intact and investigate a backup copy.

### Earlier V1.5 measurements

On a disposable Minecraft 26.2 server, 320 new chunks took 12.228 seconds after exclusions of 192 saved and 256 locked chunks. A separate fresh 500 square took 20.126 seconds. The expansion estimate was 9 seconds. The older 4,000 and 20,000 measurements below describe fresh creation on V1.0. These figures describe the earlier small expansion.

## Projects, Atlas and Timeline

Open **M → Projects** or **/ocmap → Projects**. Operators can edit when storage is healthy. Everyone connected can read and export the shared records, including notes and coordinates. Keep private information out of them. Save before switching records or reloading. Reload fetches the latest changes and discards local drafts.

### Create a project and checklist

1. Choose **New**, enter the title and note, then enter X Y Z separated by spaces or click **Here**. For a top-level project set the two link fields in the last box to `0 0`. Save and click **Current**. The number beside the title is the record ID.
2. Choose New again. The current project becomes the default parent. Click the type button to cycle through project, task, journal and bookmark. Set the parent and prerequisite together, for example `1 3` makes this a child of project 1 waiting on record 3. Zero means no link. Save each change.
3. Cycle the stage from reserved through construction, detailing, complete and archived. [+] marks finished work and [!] marks an unmet prerequisite. Clear dependencies and finish child tasks and projects before completing their parent. Cycles, missing links and deletions that would break links are rejected. Progress counts direct tasks of the current project.
4. **Capture** closes the editor and takes a local photo for a saved record on taller screens. **Gallery** writes a local HTML page in oceancanvas/journal under the world creation ID and screenshots. Copies of the same world share this client folder. Bookmarks store coordinates without teleporting.

### Read or export the Atlas

North is up. Each cell represents a 512-block region. Click a pin to inspect its entry. Switch between zone colors and land status. Brown indicates locked, green restored, blue canvas and slate boundary. Toggle pin labels between all, loaded and visited regions. Visiting a region is recorded locally after opening Projects. A visit covers a 512-block region. The filter does not restrict access to the shared data. Pins beyond the displayed region grid clamp to the edge and nearby pins can overlap. Use the list to select them.

**Export SVG + JSON** saves the selected frame under the client game directory in `oceancanvas/atlas/map-…`. The scalable map and standalone index.html show regions, pins and current visible path control lines. Past frames omit the current plan. JSON includes all records even when labels are hidden. This is a metadata export without terrain, reference images or planning vectors.

### Review history

Each edit records the author, action, time, list, current project and region map. **Snapshot using title** names a checkpoint of saved records. Once a project file exists, the server checks for changed region maps every 6,000 ticks. The newest 32 frames are retained, including named checkpoints. Keep separate backups.

Use **Timeline → Older** and **Newer** to compare counts of added, removed and edited records against the present and check for region-map changes. The Projects and Atlas tabs follow the selected frame. **Present** returns to live data. **Restore project list** requires a second click. It restores shared records and the current selection while preserving terrain, locks, zones and V1.3 planning data.

Back up `oceancanvas-native/projects-v1.json` with the world. No historical project database is imported automatically. Limits are 128 records, 28,000 serialized characters per list, 48 characters per title, 192 per note, X/Z within ±10,000 and Y from -64 through 319. The Atlas depicts region metadata. The Atlas uses region data and local visits. It does not photograph terrain automatically.

## Planning a build

Press **M** while connected and select **Planning**. Operators can save shared plans when storage is healthy. Save each draft before switching items. Reload discards unsaved edits and fetches the latest revision. If someone else saved first, reload and reapply your changes. Changes are never pushed live.

1. **Draw** a route with New. Name it, choose a type and click on the map to add points. Drag handles to adjust, right-drag to pan and scroll to zoom. Try grid or nearby snapping, smoothing, width, color and Undo. Set Y adds an elevation target at the selected point. Save.
2. **Shape** edits exact X and Z coordinates, inserts or removes vertices and simplifies, rotates, scales or moves the route. Duplicate a scenario and use View set to filter. Mark planned or built, hide or lock items as needed.
3. **Tools** selects vertices by point, brush or lasso. Combine selections and move them together. Rectangle replaces the current path. Adjust mirrored curve handles, taper, vertical limits, parent and solo view. Close path joins the ends of one path. For a shared joint, select Join paths, type a short name and click near an endpoint. Save and repeat on another path with the same name. The new endpoint snaps to the saved one. Locked neighbors block movement. Use an empty name to detach. Buffer is an approximate radial offset.
4. **Images** accepts one dropped PNG or JPEG. Alternatively put it in the client game folder under oceancanvas/imports, enter its filename and click Import. Enter minX minZ maxX maxZ in Bounds or use Register. Alternate a thumbnail point with its matching world point twice and press Apply. For three noncollinear pairs press Apply to use an affine transform. Four pairs in perimeter order automatically warp two triangles sharing the first-to-third diagonal. Crossed pairs are rejected. Zoom and pan the thumbnail for precision. Bounds clears registration. Adjust rotation, opacity and rectangular clipping. Replace and Swap A/B compare revisions. Save.
5. **Blueprint** shows saved guides in the world. Choose fixed Y, sea, surface per tile or floating, adjust range, depth mode and opacity, then choose View saved in world. Press M to return. Guides leave blocks unchanged.
6. **Study** samples loaded chunks for sections, slopes, contours, sea and coast estimates. Drainage follows steepest descent over the visible samples. Catchment groups samples by outlet. Sections follow the control vertices. Plan cut/fill compares elevations along the path. Coast delta compares the land or water side of the chosen sea level. These are local estimates. Check unloaded terrain separately.

Shared records include image names, hashes and transforms. Image bytes stay in the client cache under oceancanvas/planning-assets. Share the original separately. On a new client drop the identical file to relink, even as a viewer. Keep originals and avoid sensitive filenames.

Limits include 128 objects, 512 vertices per object, 64 elevation targets, 16 references, coordinates within 10,000 blocks of zero on each axis and serialized character budgets of 16,000 per item and 120,000 total. Closed guides with an explicit Y range can render solid faces. Runoff models loaded samples only.

## Region groups and performance

In Zones, use `Bay/Docks` for folders and `!Bay/Docks` to archive and lock. Select folder includes nested members. Archive names require physical locks. Remove the assignment before unlocking. Clearing an assignment leaves the lock in place. In Inspector choose Selection tools to mark a set, combine it with another by union, subtraction or intersection, inspect lock provenance or select archives.

Generation shows server MSPT, heap, interval GC time, rolling throughput and an ETA range based on recent samples during active work. Pauses reset the estimate. The range describes observations and does not guarantee completion.

## World Health

Cycle **Scope** through nearby, chunk, selection, all and cancel. Then click the scan button. Selection uses the marked map cells currently selected. All traverses the map grid. Online scans inspect loaded chunks only. The diagnostics export separates unavailable, restricted, edge and occupied positions. A skipped position has no health verdict.


Open **M → World Health** on a completed native Overworld. Operators can run a scan, export a report and open Recovery. Connected viewers can see the latest results. The server refreshes open maps approximately every three seconds.

1. Stand near the area you want to inspect and choose **Scan nearby**. The server checks one chunk per tick in a 9 × 9 window centered on you. It skips unavailable chunks, partial edges, restored and protected regions, structures with references and chunks containing block entities.
2. Green means sampled columns matched the baseline. Red means at least one difference. Gray means untested. The map groups results by region. A green cell does not certify an entire region. The baseline checks bedrock at -64, sand at 40, ocean biome at 48, water sources from 41 through 62, surface and ocean-floor heights, and overhead skylight at 63. Player edits can trigger findings.
3. **Trend** lists flagged column counts from the last four completed scans with coverage in this server session. Compare the same location and checked count. New scans replace the shared heatmap. Restart clears the session history.
4. **Export diagnostics** writes a text report to oceancanvas-reports in the server folder. It includes generation progress, free disk space, scan center, coverage, recent counts, seal count and up to 256 differences. A seal count of -1 means unchecked. Exports are limited to one every ten seconds.

### Advanced Recovery

Stop and back up the world before any repair. Test on a copy. Only an operator can confirm the current preview. Each preview replaces the previous one and expires after 120 seconds. The server checks the plan again before writing.

- **Preview seals** checks world-wide tracked terrain metadata. Confirm only to replace missing processed markers for known terrain. This does not change blocks. Native saves may have no legacy tracked entries. The service refuses incomplete previews and protected or restored targets.
- **Preview structure** requires a trusted pre-damage archive named oceancanvas-repair.zip beside the server launcher. Enter block X Y Z inside a contained shipwreck or monument. Review the fill and occupied counts before confirming. Intentional removals can be filled. See selective structure repair below.
- **Read only** disables manager edits and recovery when storage is unhealthy, free space falls below 2 GB, or live region records or the creation receipt fail checks. Stop the server, inspect storage, compare a trusted backup and reopen a copy. Startup admission can still refuse a corrupt world. The fallback does not lock ordinary Minecraft edits.
- Physical differences are advisory. There is no automatic terrain wipe. Restore and rewipe remain offline, copy-only operations. Saving a repair may briefly stall ticks.

## In Minecraft

The live map works on native Canvas servers. From Mod Menu, open Ocean Canvas settings while connected. The title screen can only show connection guidance.

| Action | Control |
| --- | --- |
| Inspect a region | Hover for bounds, click to select. A mint dot marks your Overworld region. |
| Select a rectangle | Click one corner and Shift-click the other. |
| Select scattered regions | Right-click each cell to toggle it. Middle-click to clear and reset zoom. |
| Zoom | Scroll over a region. The wheel changes the number of visible rows and columns. |
| Exact bounds | Open Inspector / Go to. Enter region X Z or two opposite corners such as -1 -1 0 0. Click Select coordinates. |
| Review locks | In Inspector choose Select protected. The inspector clips the displayed footprint to the canvas. Locks apply to the entire region. |
| Create or edit a zone | Select cells, choose Zones, enter a name and confirm Assign zone. Names are case-sensitive, 1–16 ASCII letters, digits, underscores or hyphens with optional slash separators and leading !. Each region belongs to at most one zone. |
| Browse or rename | Next zone cycles through saved groups. Assign a different name to the selected members to rename or merge. Remove from zone clears membership. |
| Apply a protection rule | Choose Select folder, check the selection and confirm Protect or Unlock. This changes every selected lock in one operation. Archive assignments also lock members. |
| Check progress | Generation shows current limits, progress and world creation switches. Operators can pause and resume a running job. |

A region is 512 by 512 blocks. Divide block X and Z by 512 and round down. For example, block -1 is in region -1. World generation settings are read-only after creation. Use the V1.9 commands above for live terrain transfer and the V1.8 live command for small block selections.


Press **M** or type **/ocmap** or **/oceancanvas manager**. If another mod binds M, use the command. The map refreshes every three seconds. Blue is canvas, green is restored terrain, gray is a partial region and orange is protected. North is up. Click a region to see the block bounds. At small GUI scales use the coordinates to check the selection before confirming.

Players can inspect the map. Server operators can pause and resume work. Once generation completes, choose Protect or Unlock and click again to confirm. A stale change requires a refresh. Locks persist in the world and block OceanCanvas repair and region replacement. They do not prevent players or other mods from editing terrain. Never edit the protection file while the server runs. Make a new backup after changes. Older snapshots retain older permissions.

In the server console, oceancanvas manager reports a revision. Use oceancanvas manager protect X Z REVISION or oceancanvas manager unlock X Z REVISION with region coordinates and the current revision. The manager does not grant operator access.

## Recovery in the same JAR

Stop the server before making backups or replacing regions. For a graphical multi-selection and copy workflow, run the following from the server folder. This is optional and uses the installed mod itself.

```shell
java -cp mods/oceancanvas-26.2-v253.125.72.0.jar net.oceancanvas.v2.Manager Canvas
```

Avoid older tools with a 20,000-block save. This build supports region -20 along the negative edge. Keep the matching server JAR on restart.

## Performance and limits

These measurements come from V1.0. V1.6 reuses the original scheduler and terrain algorithms. Expansion changes target selection, bounds, receipts and edge handling. The V1.2 save checks run when inspecting or editing completed canvases. The tested 4,000 square took 3 minutes 42 seconds. The fresh 20,000 square took 1 hour 9 minutes 8 seconds including save. The server used Windows, ten visible processors, a 5 GB heap, seed 4182026 and the overnight profile. The final save delayed ticks by 18 seconds. Hardware and world settings affect timing.

The engine generates a full vanilla neighbor ring to settle edge lighting. Independent runs may differ in decoration, biome blending and crossing structures. Monuments and shipwrecks have individual switches. Arbitrary structure lists, unsupported external databases and arbitrary mesh warping are outside this build. The dedicated server and multiplayer client were tested. Single-player generation and arbitrary modpacks remain unverified.

## Protected regions and archive tools

Stop Minecraft first. An Anvil region is a 512 by 512 block square. Divide X and Z by 512 and round down to obtain region coordinates. In the stopped, completed save put one pair per line in `oceancanvas-native/protected.regions`. For example `-2 -2` covers X and Z from -1024 to -513. Take a new snapshot after changing locks. Protection is scoped to the stored snapshot for region jobs and the running world's loaded locks for structure repair. Only use trusted snapshots that include the current locks. These locks cannot prevent player edits, vanilla simulation, external tools or other mods.

```shell
java -cp mods/oceancanvas-26.2-v253.125.72.0.jar net.oceancanvas.v2.WorldArchive backup Canvas clean.zip
java -cp mods/oceancanvas-26.2-v253.125.72.0.jar net.oceancanvas.v2.WorldArchive restore clean.zip Recovered
```

Use unused destinations. Whole-save restore copies the snapshot. Keep all .partial directories out of play.

## Restore to Vanilla and Rewipe to Canvas

Operate on a **current full backup** of a completed native world. Each operation creates a new save and replaces all player work, entities, inventories in containers and points of interest in the selected region of that copy. Changes after the snapshot remain only in the source world. Select a region fully inside the canvas. Avoid spawn, player locations, portals and structures that cross the selected edge.

```shell
java -cp mods/oceancanvas-26.2-v253.125.72.0.jar net.oceancanvas.v2.RegionJob vanilla clean.zip VanillaCopy 1 1
java -cp mods/oceancanvas-26.2-v253.125.72.0.jar net.oceancanvas.v2.RegionJob rewipe after-vanilla.zip CanvasCopy 1 1
```

The offline tool checks structure references on both sides of the boundary. Known crossings or missing metadata block the operation. This cannot predict future starts. Run one preview, check the impact and repeat the same command with its printed confirmation appended. Set level-name to the new folder and launch with the matching original native properties and the same JAR installed. **Do not open the prepared copy in vanilla before completion.** The pending job loads 1,024 chunks using Minecraft's seed generator for vanilla or the canvas rules for rewipe. Wait for completion and clean shutdown. For the second example make after-vanilla.zip from VanillaCopy after its job. Retain the region metadata. A manual backup rollback replaces the whole world.

These operations are experimental. Adjacent generated chunks influence decoration and lighting. Crossing structures, references from adjacent chunks, scheduled events and map or raid data can disagree. There is no block-exact seam guarantee. The regenerated area can contain cliffs or flood. Inspect the copy and keep the original. External .mcc chunks are refused.

## Selective structure repair

Keep a trusted pre-damage ZIP from the same creation beside the launcher as oceancanvas-repair.zip. Keep a separate current backup. In the completed native Overworld use an operator account and coordinates inside a fully contained native monument or shipwreck.

```text
/oceancanvas repair preview -299 49 -302
/oceancanvas repair confirm <token>
```

Use the latest token within 120 seconds. Preview checks again at confirmation. Missing blocks currently occupied by water or air can be filled, including intentional removals. Existing solid edits and inventories remain. A recreated chest can restore archived loot. Lost structure metadata and entities require a different recovery path. Saving can pause the server.
