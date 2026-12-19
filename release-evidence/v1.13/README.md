# V1.13 Minecraft checks

Source 7d56e0d1b91bcae33ef586115a58752e20aba92a. Java 25, Minecraft Java 26.2, Fabric Loader 0.19.3, Fabric API 0.157.0+26.2. Tests used copies of a completed 500-square world. runtime.txt has excerpts and labels each launch by its actual JAR checksum.

* a and b tested the unpacked data pack, a workspace task with two prerequisites, ocean water and biome at 5 52 5, and a diamond block placed in Studio at 5 105 5. The Overworld control stayed separate. Restart read back both links and the block.
* client used a Fabric client probe with the in-game Planning screen connected to a dedicated server. It invoked the polygon action twice, received four new parts plus the original inner path, checked area 192 and verified that the center stayed empty. It checked the synthetic basin spill depth of four and outlet 14, then switched the three layers. There was no pixel-level review of the overlay.
* Comparing JAR entries between that build and the released binary found one changed file, WorkspaceUpgrade.class. This adds the links command. The client, terrain generation, project graph and hydrology implementation are unchanged.
* old used the published V1.12 build on a fixture with two dependencies. links used the final V1.13 binary to restore the missing link from the archived map. The second preview found no missing links. The test read both IDs from the saved book.
* zip used the final binary and packaged Studio ZIP. It imported both prerequisites directly, checked dimension isolation and forced exterior chunk 38 38 in both dimensions. exterior.py independently checked the stopped save for full status, lighting, section data and heightmaps. The exterior comparison covers that sample only.
* IntegratedStudyTest checks multiple holes and nested islands by geometric difference, missing and cyclic dependencies, old JSON defaults and 100 deterministic flood grids with an unknown cell each.

The evidence archive includes scripts/native/integrated. The Windows harness uses the cached Loom runtime, a disposable EULA-configured test server template, nbtlib and a fresh lab path per launch. No additional scale or power-loss experiments were performed. Prior results apply to their original builds.
