# V2 work log

## 2026-11-30
- Starting HEAD 6ee05ec; CI 46495335625 success (Java 25, geometry, Fabric build). Historical AUTOMATION_QUEUE.md belongs to old recovery lineage, not v2.
- 012639d adds exhaustive flat-section oracle across all valid floor/sea combinations (actual loop bounds authoritative), plus invalid input checks.
- d1a51db wires both v2 executable regressions into Gradle check. Run 46531147385 pending when inspected; preceding run 46531134933 cancelled. No new pass claimed.
- d62b4b2 adds javap inspection of resolved Minecraft compile classpath for generator, section, palette and protochunk APIs. Exact-head run not yet visible at inspection. No mapped signatures claimed yet.
- Next: inspect exact-head CI and javap output; correct any build/probe failure at smallest scope, then design isolated native generation feasibility adapter using actual signatures. Flat profile remains prototype; no live world writes or scale tests performed.

## 2026-12-01
- Starting HEAD 40eef2f; run 46531162614 at d62b4b2 succeeded, explicitly logged OceanSectionPlanTest PASS. HEAD differs only by prior work log.
- Job 142245153966 javap confirms PalettedContainer(T, Strategy<T>), LevelChunkSection(states, biomes), setBlockState and recalcBlockCounts. Detached kernel now constructs uniform palettes and writes only differing layers for mixed sections. Caller supplies biome container and strategy; no live chunk installation, no generation hook, no claim of biome isolation or final metadata correctness.
- Added mandatory invalid-coordinate adapter admission regression. Compile and test pending CI. Next: inspect exact commit CI, inspect Strategy/PalettedContainerFactory and bootstrap APIs, add actual Minecraft palette fixture checking all blocks, fluid counts and biome preservation before any world integration. No scale tests.

- 72ea8d9 adds a native differential fixture for six sections (24,576 block/fluid comparisons, 384 biome comparisons, occupancy and tick flags). Uses independently written vertical oracle and vanilla per-block reference. Actual mapped signatures checked against job 142245153966. Fixture requires bootstrapped strategy/biomes/materials; not yet invoked or compiled in verified CI. Exact-head combined status empty and PR-only workflow lookup empty at 81665a0; push CI unknown. Next: inspect Strategy/factory/bootstrap APIs and wire fixture into mandatory executable runtime test; do not claim a pass until invocation is evidenced.
