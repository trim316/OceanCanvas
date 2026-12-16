# V1.4 Minecraft validation

Source 9b3f10625ce79f9c035b854eab8225e56314537c. Java 25, Minecraft 26.2, Fabric Loader 0.19.3 and Fabric API 0.157.0+26.2. Offline build passed. All 39 unit tests passed including mixed dependency cycles, completion constraints and bounded history with region preservation.

The [probe](../../scripts/native/projects) used a disposable copy of the V1.3 500-block canvas. Both client and server JAR hashes matched the package in both sessions. The [log](runtime.txt) covers viewer refusal, operator promotion, project selection, child task creation, named snapshot, deletion, restore, export and stale request rejection. After stopping and copying the world, a fresh client loaded both records at revision 6 as a viewer. The persisted file hash was unchanged. Offline test clients showed Minecraft chat verification notices.

![Project task](projects.png)
![Earlier frame before restoration](timeline.png)
![Atlas after restoration](atlas.png)

The [SVG](atlas.svg) contains both pins and preserves the ampersand in the title. The [JSON](projects.json) preserves the active project and task parent. Run python scripts/native/project_checks.py at repository root to check the binary, log and export samples. Only manager registration, screen integration and new project classes differ from V1.3 after version and manifest normalization.

Retained V1.0 measurements were 222.127 seconds for 4,000 and 4,148.236 seconds for 20,000. Generation was unchanged. V1.1 through V1.3 evidence remains in the adjacent directories. This run did not exercise the five-minute map checkpoint, capture button, every label mode, maximum-size records, concurrent human players or arbitrary modpacks.
