# V1.21 follow-up certification on Minecraft Java 26.4.1

The installed JAR is the published release. The test-only observer and ordered chunk loader are compiled separately and never packaged with it.

* **Guardian spawning** — A monument at 272, 240 in the 4,000-block save was observed with a simulated creative player at 312.5, 74, 240.5. Four new guardian UUIDs were counted inside monument bounds after 13 server ticks. No summon command or explicit spawner call was used.
* **Recovery** — [Guest run](https://github.com/trim316/OceanCanvas/actions/runs/51164721208) killed a VM during a live restore. A full temporary filesystem prevented rollback on first reboot. The affected region checksum stayed unchanged. After space returned the server rolled back five files and verified the original stone block. This covers guest power loss and ENOSPC, not physical storage damage.
* **Exterior** — The ordered regression ran the same seed and eight exterior chunk requests on two fresh saves with one generation worker. One server had Fabric and the test probe, the other additionally loaded OceanCanvas. Every decoded block state and biome cell in all 24 sections per sample matched. Heightmaps and structure records matched and all samples were FULL and lit. An earlier concurrent run had block differences at four points and heightmap differences at two. A separate pre-generated 500 world versus fresh vanilla also differed near the boundary. These comparisons establish the controlled result only. They do not establish deterministic generation across schedules.

To rerun on Windows from the repository root with Java 25, nbtlib, NumPy and cached Loom assets, pass the 4,000-block lab containing the original server.properties, eula.txt, mods and harness.gradle to `python scripts/native/exterior.py LAB NEW_DIRECTORY`. For the guardian test copy the stopped 4,000-block world to another isolated lab, use the same server settings and change the working directory in its harness. From runtime-src run `gradlew.bat --offline -I ../scripts/native/guardian/probe.gradle -Dguardian.lab=ABSOLUTE_LAB guardianJar`, then `gradlew.bat --offline -I ABSOLUTE_LAB/harness.gradle acceptWorld`. Check for a positive TICK_TEST_RESULT inside a monument. Never install the probe in a player world.

## Concurrent maximum dimensions

Studio and Ruby each generated 1,562,500 chunks concurrently in 10,097.138 seconds on a copy of the completed 20,000-block Overworld. Both passed restart probes at their center and opposite corners. Independent disk audits checked 400 million columns per dimension. Each excludes 1,199,179 structure or obstructed columns from its open-water sky profile. The 6 GiB dedicated-server test allowed 240 seconds per tick for long disk flushes. Checkpoint saves delayed gameplay. Run large jobs unattended.

Use `python scripts/native/recertify.py` to validate the checked-in results. The original measurements and post-release observations cover the same binary.
