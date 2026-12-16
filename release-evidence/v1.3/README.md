# Minecraft 26.2 planning validation

Source e07814719648c9fed2ba87515b83b18405d12731. Java 25, Loader 0.19.3 and Fabric API 0.157.0+26.2. Offline Gradle build passed 36 tests across eight suites. Both dedicated server and client mod directories matched the [package hash](../../release/v1.3/JAR-SHA256.txt) in both sessions.

The [test harness](../../scripts/native/planning) drove Minecraft on a disposable 500-block canvas. [Log excerpts](runtime.txt) cover denied writes, operator editing, stale revision rejection, a saved route and two-point PNG registration. On restart from a copy with a fresh client the viewer loaded both records, initially lacked the texture and relinked the original locally. Both renders reported 109 lines and one tile. The final camera was held above the projection for visual confirmation.

![Workspace](workspace.png)
![Loaded terrain section](study.png)
![Projected route and reference after restart](blueprint.png)

Run python scripts/native/planning_checks.py from the checkout for artifact, log and V1.2 binary comparison checks. The generation engine and scheduler are unchanged. Retained V1.0 measurements were 222.127 s for 4,000 and 4,148.236 s for 20,000. V1.2 measured 20.263 s for 500. No new scale benchmark was run.

The Minecraft exercise covered one PNG tile. JPEG, large tiled imports, three-point transforms, all editing combinations, single-player and arbitrary modpacks lack equivalent coverage.
