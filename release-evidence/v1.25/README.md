# OceanCanvas V1.25 validation

The production JAR was built from [b941c39](https://github.com/trim316/OceanCanvas/commit/b941c390c194fce46d9c40255d7e4f3f93154c5c) with Java 25. All 69 production tests passed. The [recorded observations](results.json) include selected log lines and file hashes. The [automated release check](../../scripts/native/v125_checks.py) compares the JAR with the preceding release and checks the observed outcomes.

## Saved features and historical data

- A local Minecraft Java 26.4.1 server with Fabric Loader 0.20.1 read a separate 500-block save. A search of 961 saved records found two bookmarks. The first implementation rejected a mixed biome palette at the boundary. The corrected reader accepts both 64-cell and 4,096-cell biome containers and rejects mismatched array lengths.
- Cancellation and an invalid token left the project absent. A loaded-chunk search then added the ocean biome. Confirming the old saved preview failed and preserved the new project byte for byte. A new preview added the mineshaft starting in chunk 4,12. The third saved search found zero new entries. Project bytes were checked after shutdown.
- The Minecraft client opened Projects, selected Atlas, searched around the player and queried status. The preview left the project empty until the final click. The resulting frame contained ocean and mineshaft bookmarks.
- A separate migration fixture exercised nine classic store names and 27 indexed records. The operation entry used historical fields. The other stores contained schema and marker data. The test checked that all nine original hashes survived shutdown and that no protection locks were added. This is a conversion and preservation test, not proof of semantic interpretation of every historic field.
- A paired export and import test checked Ruby and Cove overlays, two Timeline frames and a byte-identical gallery image. Expansion of Ruby did not change the saved Cove state or initiate an Overworld expansion.

## Maximum scale

On December 26, 2026 the dedicated server opened a copy of the audited 20,000-block world with a 5 GiB heap and ordered background generation. After cancellation and restart, the deep scan ran from 14:39:19 to 16:01:18 (1 h 21 min 59 s). All 1,562,500 stored records were present. The scan checked 389,464,064 columns in 1,521,344 eligible chunks. It excluded 41,156 chunks from blank-ocean comparisons. Zero issues were flagged. The server then stopped cleanly.

The maximum scan started before the final Atlas screen was connected. The release check compares every packaged entry against that run. Only ProjectScreen, Projects and its Package class changed. The saved reader, health checks and generation engine match. The published JAR itself was used for the saved search, conversion, UI, expansion and cross-dimension transfer tests.

The [previous generation timings and exterior controls](../v1.22/) remain applicable. A saved survey inspects eligible columns, skips terrain expectations on occupied and restricted chunks, and cannot prove equivalence of every vertical block, light value or structure interior. The [roadmap](../../docs/roadmap.md) records limits and migration guidance.

## Reproduction on a prepared lab

Use a fresh destination each time. Pass an absolute path to the tested JAR. The local harness uses offline Gradle caches, Minecraft assets, matching stage configuration, and Python with nbtlib. Do not use active worlds.

    python scripts/native/saved_atlas_checks.py D:/oc33release500 D:/newServer JAR
    python scripts/native/multidimension/client.py D:/newClient D:/oc33release500 JAR savedatlas
    python scripts/native/multidimension/client.py D:/newBundle D:/oc31rates JAR bundle timeline
    python scripts/native/multidimension/client.py D:/newMerge D:/oc31rates JAR merge PACKAGE.oceanproject timeline
    python scripts/native/stored_checks.py D:/oc33release20000 D:/newMax JAR deep 20000
