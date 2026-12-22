# V1.20 Minecraft 26.2 validation

Run python scripts/native/forecast_checks.py at the repository root. The optional lab prefix collects extracts from the original stopped labs. The controller jobs run a historical runtime and are excluded from the V1.20 performance measurements.

The release build passed 63 Gradle tests. The release candidate source is b31ab657363030474a33bb738e42bf7e7662bc84. Client, server and generation labs installed the same SHA-256 recorded in JAR-SHA256.txt.

## Native generation

Fresh worlds used seed 4182026, overnight profile, vegetation on, 5 GiB heap and ten active processors. Each stage used stage.py --native followed by verify_stage.py. Each numbered directory contains the runtime observations, acceptance report and offline save audit. Timings include generation through receipt issuance, excluding subsequent offline scans. The fresh 20,000 run is also the overnight time test.

| Blocks per side | Chunks | Seconds |
| --- | ---: | ---: |
| 500 | 1,024 | 21.210 |
| 5,000 | 98,596 | 323.919 |
| 20,000 | 1,562,500 | 4,356.812 |

The first 500 lab halted at 78 chunks under competing disk I/O during a 19 GiB copy. Its failed run is excluded. The watchdog was retained. The replacement was a fresh world after the copy ended. Large generation runs produced tick delays. The automated log checker lacks a dedicated LIGHT-DIAG summary. The disk audit covers lighting flags and heightmaps with additional sky checks, excluding obstructed columns from open-water profiles.

overworld.txt includes the JAR hash, creation receipt hash, full restart log hash and server markers on a disposable copy. The fresh world reopened without starting a replacement job. The accepted V1.19 dual save was also copied and reopened with V1.20. reopen.txt confirms Studio and Ruby completion plus six water probes. V1.19 remains the generation measurement for that pair.

## Expansion

multidimension/run.py rates timed 64 Ruby positions. rates_restart tested the same preview after restart and checked that Cove had no rate file. The larger preview had 176 fresh positions and an estimate of 26 seconds. The Minecraft client imported both planning sheets, received the same rate for an all-retained smaller preview and queued only Ruby. The test confirmed no Overworld request or change to Cove generation state. See MapTest.java and client.py. These are measurements on a small fixture. They are not a promise of future performance.

## Historical radius controllers

The [1k workflow](https://github.com/trim316/OceanCanvas/actions/runs/50952670803) and [2k workflow](https://github.com/trim316/OceanCanvas/actions/runs/50961887316) succeeded with pinned runtime 259de0be6085e06ce8efcf0a11e4a6679328e32d. The original 2k job had paused at 9,800 following a November restore exception. Only a clone matching both known file hashes could replay the last verified prefix. The failed journal was retained. The job that ran segment 404 was cancelled during artifact handling. The revised controller verified and uploaded checkpoint 405 at 11,034 of 62,500 restore positions (artifact 17510160083), then queued the next segment. This is a continuing historical campaign, separate from V1.20 certification.
