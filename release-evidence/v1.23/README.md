# OceanCanvas V1.23 validation

The [production source](https://github.com/trim316/OceanCanvas/commit/b5072fd301548da9940a02fb131ebe22d431c4b8) built with Java 25. All 67 production tests passed. The [observations](results.json) contain selected Minecraft log lines, full log hashes and hashes of the installed mod. The client test used a separate test driver that is excluded from the release JAR.

| Minecraft Java 26.4.1 test | Result |
| --- | --- |
| Dedicated server, completed 500-block save | Cancelled, restarted and read 1,024 records. Sampled 2,904 columns in 726 chunks. Skipped terrain comparison for 298 chunks. No issues. |
| Change one seafloor cell at 0,40,0 and flush | Exactly one issue at chunk 0,0. |
| Minecraft client and local server | Opened manager, selected World Health and cycled to stored. Scan displayed 726 checked, 298 skipped and zero flagged. |
| Dedicated server, completed 4,000-block save | 199 seconds after restart of scan. Read 62,500 records, sampled 237,556 columns in 59,389 chunks and excluded 3,111 from terrain comparisons. Zero missing or flagged. |

Run scripts/native/stored_checks.py with a stopped test stage folder, a new lab path and the JAR. Append 4000 for the larger stage. Run scripts/native/multidimension/client.py with a completed 500-block stage as the second argument, a new lab path as the first, the JAR as the third and stored as the fourth. These harnesses require a prepared Fabric development environment, local Minecraft assets and the matching stage configuration.

The new scan has a maximum geometry test for 1,562,500 chunks. A full 20,000-block interactive scan was not timed. The [existing maximum-scale generation and offline audit](../v1.22/) apply through the [binary comparison](../../scripts/native/v123_checks.py). Saved column sampling can miss unsampled edits. The check does not grant repair permissions.
