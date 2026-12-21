# V1.17 Minecraft validation

The release artifact was built from c768cfb388314f35142c19f0421616edde315b4c for Minecraft Java 26.2 with Fabric Loader 0.19.3, Fabric API 0.157.0+26.2 and Java 25. Gradle passed 59 tests with zero skips. Run python scripts/native/concurrent_checks.py from the repository root to compare the JAR, saved audit results, progress and runtime evidence.

## Concurrent generation

The cert fixture used a stopped copy of the completed Overworld, a fresh Studio pack and an additional Ruby pack. Both started at zero. Timed from the start of command previews through the last COMPLETE response. The 9,413.318 seconds include periodic saves. Final flush, shutdown, audit, copy and restart are separate. Both canvases used seed 4182026, vegetation on, overnight profile, 10 active processors, 6 GiB heap, view and simulation distances 2, max-tick-time=240000 and no players, exclusions or locks. The server reported 390 tick delay warnings, largest 46.953 s. Windows performance counter discovery failed at startup. The earlier Overworld measurements remain associated with the original production build.

The server clock crossed midnight. Read progress.csv in row order. Studio began at 21:43:08 and finished at 00:17:51. Ruby began at 21:43:09 and finished at 00:20:00. Both advanced on the same Minecraft server. First checkpoints overlapped separate disposable migration tests on this machine. Numbers are measurements for this host and configuration.

During early testing, concurrent Minecraft template palette lookups threw ConcurrentModificationException. A second trial with the cache fix exhausted most of the available heap before the first shared save and was stopped. The release uses a concurrent palette lookup cache and divides queue and checkpoint budgets between active secondary jobs. Neither trial is included in the successful run. The measured run used fresh target dimensions and the exact published binary from start to finish.

## Physical checks

The read-only script check_native_save.py checked each dimension separately after shutdown. It validates the signed completion state, every target chunk's status, coordinates, light flag, ocean cells, the four heightmap array signatures and open-water skylight profiles. It decodes selected NBT records and verifies light propagation at affected boundaries. Structure counts describe saved starts. They do not establish that every loot chest or every heightmap value was inspected.

Minecraft logged 81 unsafe terrain reads for sculk_patch_deep_dark. There were five implicated interior coordinates and one outside. Diagnostics lacked a dimension name. The additional diagnostics.py check decoded every block in all ten potentially affected interior chunks. Only expected canvas layers and aquatic plants were present. Exterior terrain is outside the ocean-layer contract. The reopen test used a separate copy, checked COMPLETE and read water at Y=55 at the center and opposite corners in both dimensions.

## Planning and migration

- ui created a road and reference in Ruby, traveled to empty Cove and created a different road with the same identifier. The Blueprint renderer emitted one segment and one image tile, then one segment and zero tiles, then restored the original Ruby output on return.
- plans reopened a copy with Ruby converted to a schema 1 fixture. It normalized the historical identifier, kept the reference, verified that Cove's saved planning data stayed equal and promoted both built plans to their own Atlas.
- before imported historical workspace data using V1.16. after restored phases, milestones and blockers from the archived import using V1.17. historical exercised fresh import with packed Atlas stops. These tests also check blocker editing and duplicate prevention.

The evidence covers the named schemas and cases. It does not certify unknown data formats, third-party generators, more than two simultaneous maximum jobs, or recovery of missing local image bytes.
