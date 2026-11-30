# V2 work log

## 2026-11-30
- Starting HEAD 6ee05ec; CI 46495335625 success (Java 25, geometry, Fabric build). Historical AUTOMATION_QUEUE.md belongs to old recovery lineage, not v2.
- 012639d adds exhaustive flat-section oracle across all valid floor/sea combinations (actual loop bounds authoritative), plus invalid input checks.
- d1a51db wires both v2 executable regressions into Gradle check. Run 46531147385 pending when inspected; preceding run 46531134933 cancelled. No new pass claimed.
- d62b4b2 adds javap inspection of resolved Minecraft compile classpath for generator, section, palette and protochunk APIs. Exact-head run not yet visible at inspection. No mapped signatures claimed yet.
- Next: inspect exact-head CI and javap output; correct any build/probe failure at smallest scope, then design isolated native generation feasibility adapter using actual signatures. Flat profile remains prototype; no live world writes or scale tests performed.
