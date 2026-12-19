# V1.14 Studio validation

Source 2772fff67950099e38633ffdcdf1882559274d94. Minecraft Java 26.2, Java 25, Loader 0.19.3 and Fabric API 0.157.0+26.2. Disposable copies of a completed 500-block native world and the V1.13 Studio pack. Test harnesses are in scripts/native/dimensions. The release includes the unchanged data pack.

## Checks and binary identity

runtime.txt labels excerpts with the exact SHA-256 of each installed JAR. All tests used the development build number 26.2-v253.125.68.0. Compare hashes to distinguish builds.

* The a and b runs protected Studio region -1 -1, paused at cursor 279, resumed after restart and scheduled an east/south expansion. Their older lighting logic left 172 dark open-water samples in two edge chunks in a subsequent run. Those results establish checkpoint and lock handling only. The original water test also targeted a retained position. The corrected test selects fresh chunk 35 3.
* After adding neighbor tickets and pending-light checks, the g run repeated the expansion from that saved checkpoint in Minecraft. The 890-square pass took approximately 24 seconds from RUNNING to COMPLETE, including existing positions. Of 3,136 positions, 256 were locked and 1,046 saved positions were retained. The preflight identified 1,066 new positions. The stopped-save audit checked the other 1,834 positions for full status, isLightOn and heightmap presence, and found zero dark samples on the checked open columns. It does not check every opaque block, sky propagation path or heightmap value. Retained chunk 38 38 matched the saved Overworld control including all four heightmaps.
* ui2 exercised the Studio manager in a connected Minecraft client. The operator opened Generation and Studio, entered 0 0, previewed a protection change and confirmed it. entities restored a tagged pig from a same-world backup. Minecraft rejected duplicate insertion and found no matching pig in the Overworld. These runs and g used the same JAR. Comparing its entries against the release showed changes only to FeatureCatalog and Maintenance for Atlas dispatch.
* h and i used the exact release JAR. On a copied expanded world, lock 0 0 prevented recovery. After unlock, JDI interrupted Studio recovery before commit. The journal contained only the three Studio region, POI and entity files. Restart restored the original gold block. A confirmed retry restored air and left the Overworld iron block intact. The original creation intent, receipt and project book matched byte for byte before expansion and after recovery. This tests a JVM interruption. The V1.12 virtual power cut and full-filesystem tests remain historical.
* atlas2 used the release JAR to sample nine loaded Overworld chunks and save the minecraft:ocean bookmark. A second preview found no new entries. No dedicated landform or built-plan fixture was exercised.

## Reproduction

Use a fresh lab directory per test and the cached Loom test template with the server EULA already accepted. run.py takes LAB TEMPLATE JAR WORLD MODE and optionally a same-world donor ZIP for recovery. Use start, resume and expand in sequence on copies of the preceding stopped world. Use a prepared Studio world with the 500-square bounds and exterior controls from the V1.13 test. Use crash then restart on copies of the expanded world, or donor then entities with an offline archive. The harness creates and modifies only the disposable copies. audit.py requires nbtlib and numpy and assumes the fixture lock. Client automation uses client.py, a copied completed Studio lab, and its matching JAR.

Historical V1.0 generation timings remain reference measurements. Neither the Overworld nor Studio was benchmarked at maximum scale on this build.
