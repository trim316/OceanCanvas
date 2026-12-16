# OceanCanvas for Minecraft Java 26.2

[Download the tested JAR](OceanCanvas-26.2-1.0.jar) and [verify its SHA-256](JAR-SHA256.txt). The Fabric build identity is 26.2-v253.125.54.3. [Server evidence](../../release-evidence/native-54.3/README.md) covers the fresh-world generation engine. Final project certification remains open. Keep existing worlds separate.

Use a fresh dedicated server directory with Java 25, Fabric Loader 0.19.3 and Fabric API 0.157.0+26.2. Install the API and OceanCanvas-26.2-1.0.jar in mods. The mod identifies itself as 26.2-v253.125.54.3. No map mod is needed. Review the Minecraft EULA. Reserve at least 12 GB plus space for copies.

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

## Measurements and limits

Fresh Windows worlds using the launch settings above took 24.354 seconds for 500, 372.447 seconds for 4,000, 652.247 seconds for 5,000 and 4,501.998 seconds for 20,000. Generation timing includes the final save. The fresh overnight run supplies the 20k measurement. One final save delayed ticks by 9.6 seconds. Performance depends on hardware.

Native diagnostics check pending lighting and saved data. The disk audit checked all chunk statuses, light flags, positions, ocean palettes and four heightmap signatures. The Y 48 through 63 sky profile excludes obstructed columns. Native generation does not emit the legacy relight summary.

Vanilla generates the exterior. Separate runs can differ in decoration and crossing structures. No block-exact seam guarantee applies. The tested JAR restored loot and preserved edited inventories on a disposable vegetated save. A separate server probe observed a new guardian inside the repaired monument. Integrated client, visual QA, the historical project readiness matrix and arbitrary modpacks remain unverified.

## Protected regions and archive tools

Stop Minecraft first. An Anvil region is a 512 by 512 block square. Divide X and Z by 512 and round down to obtain region coordinates. In the stopped, completed save put one pair per line in `oceancanvas-native/protected.regions`. For example `-2 -2` covers X and Z from -1024 to -513. Take a new snapshot after changing locks. Protection is scoped to the stored snapshot for region jobs and the running world's loaded locks for structure repair. Only use trusted snapshots that include the current locks. These locks cannot prevent player edits, vanilla simulation, external tools or other mods.

```shell
java -cp mods/OceanCanvas-26.2-1.0.jar net.oceancanvas.v2.WorldArchive backup Canvas clean.zip
java -cp mods/OceanCanvas-26.2-1.0.jar net.oceancanvas.v2.WorldArchive restore clean.zip Recovered
```

Use unused destinations. Whole-save restore copies the snapshot. Keep all .partial directories out of play.

## Restore to Vanilla and Rewipe to Canvas

Operate on a **current full backup** of a completed native world. Each operation creates a new save and replaces all player work, entities, inventories in containers and points of interest in the selected region of that copy. Changes after the snapshot remain only in the source world. Select a region fully inside the canvas. Avoid spawn, player locations, portals and structures that cross the selected edge.

```shell
java -cp mods/OceanCanvas-26.2-1.0.jar net.oceancanvas.v2.RegionJob vanilla clean.zip VanillaCopy 1 1
java -cp mods/OceanCanvas-26.2-1.0.jar net.oceancanvas.v2.RegionJob rewipe after-vanilla.zip CanvasCopy 1 1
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

In the 4k region test, 252 of 1,024 chunks had different water or plant placement after Rewipe. Structures, heightmaps and block entities matched. All 132 neighboring chunks matched in the compared fields after both operations.
