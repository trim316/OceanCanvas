# OceanCanvas 26.2-1.0.1-beta.1

This is a **prerelease for fresh worlds and disposable copies**. The Forever World certification in docs/PRODUCTION_SCALE_RELEASE.md is outstanding. Keep original worlds and their backups separate.

[Installable JAR](OceanCanvas-26.2-1.0.1-beta.1.jar) · [Source](https://github.com/trim316/OceanCanvas/tree/5e3e6efb0facfc0c1e8dd3adb0e9d2940e577502/runtime-src) · [Feature status](../../docs/roadmap.md)

SHA-256 of the locally tested binary is `4c6de789b6a209815b76b61d71ee524d46877b6f68ec64690a2d8371a9150e7f`. The legacy command adapter still displays its recovery version 26.2-1.0.0. Use Fabric's mod list and the hash to identify this build.

## Start a world

Use Java 25, Minecraft Java 26.2, Fabric Loader 0.19.3 and Fabric API 0.157.0+26.2 on a dedicated server. Put one OceanCanvas JAR and Fabric API in mods. No map mod is needed. Use a fresh directory, review the Minecraft EULA and choose an unused level name. Allow at least 12 GB free for 20k plus room for backups and copies. Keep generation private.

```properties
level-name=Canvas
level-seed=261203
level-type=minecraft:normal
generate-structures=true
gamemode=creative
pause-when-empty-seconds=0
server-ip=127.0.0.1
simulation-distance=2
view-distance=2
```

Launch from the server directory. Substitute your launcher filename.

```shell
java -Xmx5G "-Doceancanvas.newSize=4000" "-Doceancanvas.profile=overnight" "-Doceancanvas.vegetation=true" -jar fabric-server-launch.jar nogui
```

Change 4000 to 20000 for a new larger world. A centered square spans minus half the size through half minus one on X and Z. Sizes are multiples of 32 from 32 through 20000. Sand ends at Y 40 and water at 62. The center is open water. Use Creative flight.

- `oceancanvas.vegetation` defaults to false for compatibility. True adds vanilla seagrass and kelp in the interior.
- `oceancanvas.monuments` and `oceancanvas.shipwrecks` default to true. Use false to disable either native start type. Global generate-structures must also be true. Vanilla exterior starts may cross the border.
- Keep size, seed, structure settings and vegetation unchanged after creation. Nondefault rules extend the creation identity. Older JARs may reject them. Never remove the intent or saved receipt. Retain pre-upgrade backups.
- Profiles quiet, balanced (default), overnight and custom cap outstanding tickets at 32, 96, 128 and `oceancanvas.maxPending` (2–128) respectively. Profiles can change between launches. Heap, tick work, ticket pressure and slow chunk loads reduce admission. Storage errors, sustained pressure or stalled work can halt a job.
- Use `/oceancanvas status`, `/oceancanvas pause` and `/oceancanvas resume`. Operators control admission. Active tickets drain while paused. Pause does not persist across restarts. Omit the slash in the console. Wait for **OC finished COMPLETE** before play. Type `stop` and wait for shutdown. After an interruption restart with the same world settings. Already generated chunks are checked again. On FAILED preserve logs and save before diagnosing.
- Without the size property the legacy commands load. Keep legacy operations away from valued saves. This beta does not import historical project rules or archive locks.

## Protected regions and archive tools

Stop Minecraft first. An Anvil region is a 512 by 512 block square. Divide X and Z by 512 and round down to obtain region coordinates. In the stopped, completed save put one pair per line in `oceancanvas-native/protected.regions`. For example `-2 -2` covers X and Z from -1024 to -513. Take a new snapshot after changing locks. Protection is scoped to the stored snapshot for region jobs and the running world's loaded locks for structure repair. Only use trusted snapshots that include the current locks. These locks cannot prevent player edits, vanilla simulation, external tools or other mods.

```shell
java -cp mods/OceanCanvas-26.2-1.0.1-beta.1.jar net.oceancanvas.v2.WorldArchive backup Canvas clean.zip
java -cp mods/OceanCanvas-26.2-1.0.1-beta.1.jar net.oceancanvas.v2.WorldArchive restore clean.zip Recovered
```

Use unused destinations. Whole-save restore copies the snapshot. Keep all .partial directories out of play.

## Restore to Vanilla and Rewipe to Canvas

Operate on a **current full backup** of a completed native world. Each operation creates a new save and replaces all player work, entities, inventories in containers and points of interest in the selected region of that copy. Changes after the snapshot remain only in the source world. Select a region fully inside the canvas. Avoid spawn, player locations, portals and structures that cross the selected edge.

```shell
java -cp mods/OceanCanvas-26.2-1.0.1-beta.1.jar net.oceancanvas.v2.RegionJob vanilla clean.zip VanillaCopy -2 -2
java -cp mods/OceanCanvas-26.2-1.0.1-beta.1.jar net.oceancanvas.v2.RegionJob rewipe after-vanilla.zip CanvasCopy -2 -2
```

Run one preview, check the impact and repeat the same command with its printed confirmation appended. Set level-name to the new folder and launch with the matching original native properties and this beta installed. **Do not open the prepared copy in vanilla before completion.** The pending job loads 1,024 chunks using Minecraft's seed generator for vanilla or the canvas rules for rewipe. Wait for completion and clean shutdown. For the second example make after-vanilla.zip from VanillaCopy after its job. Retain the region metadata. A manual backup rollback replaces the whole world.

These operations are experimental. Adjacent generated chunks influence decoration and lighting. Crossing structures, references from adjacent chunks, scheduled events and map or raid data can disagree. There is no block-exact seam guarantee. The regenerated area can contain cliffs or flood. Inspect the copy and keep the original. External .mcc chunks are refused.

## Selective structure repair

Keep a trusted pre-damage ZIP from the same creation beside the launcher as oceancanvas-repair.zip. Keep a separate current backup. In the completed native Overworld use an operator account and coordinates inside a fully contained native monument or shipwreck.

```text
/oceancanvas repair preview -299 49 -302
/oceancanvas repair confirm <token>
```

Use the latest token within 120 seconds. Preview checks again at confirmation. Missing blocks currently occupied by water or air can be filled, including intentional removals. Existing solid edits and inventories remain. A recreated chest can restore archived loot. Lost structure metadata and entities require a different recovery path. Saving can pause the server.

## Measurements and limitations

The exact beta generated a fresh 4,000 square with vegetation, monuments and shipwrecks in **160.920 seconds** from first generation tick through save on Windows with a 5 GB heap, ten visible processors and overnight profile. Offline checks passed all 62,500 chunks and sampled sky light in 57. The restored region completed in 16.990 s and its subsequent rewipe in 3.933 s, excluding offline copying. These are machine-specific measurements.

Earlier recovery builds took 238.841 s for 4k and about 63m27s for 20k with a stop and restart. The latter is historical performance context. Earlier exterior, guardian and loot checks are scoped to those builds. No graphical client, arbitrary modpack or hard power-loss guarantee is provided.
