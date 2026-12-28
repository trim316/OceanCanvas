# Release reconciliation for Minecraft Java 26.4.1

## V1.28 for Minecraft Java 26.4.1

V1.28 adds 16 × 16 chunk protection for historical imports and restart checkpoints for scheduled deep surveys. On this build, ordered generation took 292.603 seconds for 4,000 × 4,000 and 5,089.992 seconds for 20,000 × 20,000. The 20K scan checked 389,464,064 columns with no missing records or flagged issues.

Older versions ignore imported chunk locks. Keep a complete pre-upgrade backup. Importing locks does not restore owners, permissions, biome overrides or historical jobs. Missing media still needs an original file. Exterior decoration can vary with vanilla scheduling.

[Download the installation bundle](https://github.com/trim316/OceanCanvas/releases/download/v1.28/OceanCanvas-V1.28-install.zip) | [Guide](../release/v1.28/README.md) | [Measurements](../release-evidence/v1.28/README.md)

Reconciled against the [original requirements](https://github.com/trim316/OceanCanvas/blob/0af865b/docs/roadmap.md) and [production scale requirements](PRODUCTION_SCALE_RELEASE.md). This table supersedes the dated status entries below. The original priorities describe feature areas. A validated example is evidence only for its tested scope.

| Priority | Delivery and verification | Remaining limits |
| --- | --- | --- |
| Physical health and recovery | WorldHealth samples blocks, biomes and structures with region, selection and nearby scopes. Diagnostics, heatmaps and confirmed repairs use protection checks. Full offline disk audits and the [power-loss exercise](../release-evidence/v1.21/recertification/) passed. | The [deep scope](../release-evidence/v1.24/) reads saved Overworld records including unloaded chunks. It checks every column of eligible chunks until the first failed check. Quick mode samples four columns. Other interactive scopes require loaded terrain. A scan does not certify every block of a modified world. |
| Adaptive pregen | Admission controls, idle profile, saved progress, pause and resume, reports, save and health scheduling. V1.22 adds worker count and a rate-based interval. The ordered 20,000 run completed in 5,014.484 seconds. | Estimates depend on samples. Destructive copy jobs require confirmation. Scheduling is limited to supported actions. |
| References and geometry | PlanningScreen provides alignment, point picking, four-point warp, clipping, A/B comparison, relinking, handles, brushes, selection operations, endpoint links, hierarchy, taper, guides and solo mode. [Earlier tests](../release-evidence/v1.19/) and V1.21 layer isolation retained. | Original media must exist for exact restoration. Combined tool sequences are not exhaustively verified. |
| Blueprint and analysis | Projected image tiles, vertical guides, solid volumes, display controls, contours, deviation, catchment and drainage tools, ghost scale, buffers and stamps. V1.21 verified independent render layers. | Terrain analysis uses available cells and is advisory. No hydrological simulation of future edits. |
| Organization and history | Projects, region inheritance, explain, checklists, links, milestones, snapshots, history, recovery and archive readers. The V1.21 transfer test checked Timeline frames and media bytes. | The searchable index now includes operation history, test runs and seven state stores. Historical jobs are never replayed. Unknown databases remain available as field archives. |
| Atlas and export | Loaded and saved feature discovery, plan promotion, styles and label visibility, static SVG and HTML, Timeline and .oceanproject transfers. [V1.21 evidence](../release-evidence/v1.21/) covers a small multi-layer project. | Packages omit terrain. Media and history limits are documented. The saved catalog covers full records within a chosen radius of up to 32 chunks. A preview adds bookmarks only after confirmation. |
| Expansion and dimensions | Asymmetric growth, retained and protected counts, storage and throughput estimates, independent dimensions. Concurrent Studio and Ruby generation, restart and 800 million columns passed on unchanged V1.21 code. | Timing depends on hardware. Expansion retains the original launch size and requires backups. |

### V1.27 handoff

Build `v253.125.81.0` for Minecraft Java 26.4.1 adds an operator control to schedule a save and full stored survey when generation completes. The same deep action supports recurring schedules. [Validation](../release-evidence/v1.27/) covers 72 automated tests, post-generation sequencing, a planned shutdown mid-job, report retrieval after restart and the in-game controls. It reuses the [20K deep survey](../release-evidence/v1.25/) and [generation benchmarks](../release-evidence/v1.22/).

Pending deep jobs use the existing job format with a new action. Cancel pending deep schedules before downgrading. No terrain or network format changes. A stopped server cannot run jobs. Active deep scans restart from the beginning on reopening. Legacy health and both schedules still use loaded terrain. The workflow never initiates destructive terrain replacement. Future testing should cover concurrent maintenance on hosts with slower disks.

### V1.26 handoff

Build `v253.125.80.0` for Minecraft Java 26.4.1 adds an operator preview and confirmation for active historical player zones and structure protections. [Release checks](../release-evidence/v1.26/) include 72 automated tests, negative coordinates, stale and malformed input, in-game confirmation and server restart. The generator and saved health reader are unchanged. No save schema, configuration or packet format migration is required. Install V1.26 at both ends to use the new manager action.

The import is optional and additive. A region lock protects a larger area than a historical block or chunk mask. Legacy owners and permissions remain historical information. The tool reads both saved locations, so check for retired protections in older copies. Recheck after expansion. The previous release notes below describe the earlier index-only behavior.

### V1.25 handoff

Build `v253.125.79.0` targets Java 25, Minecraft Java 26.4.1, Fabric Loader 0.20.1 and Fabric API 0.170.0+26.4.1. See [production source](https://github.com/trim316/OceanCanvas/commit/b941c390c194fce46d9c40255d7e4f3f93154c5c) and [runtime evidence](../release-evidence/v1.25/). The release preserves existing saves, configuration and packet encodings. Both endpoints need V1.25 for the savedAtlas request. Existing project histories retain the 32-frame and 128-item bounds.

- **Implemented and exercised** — saved discovery, preview cancellation, changed-project rejection, confirmation, duplicate suppression, historical search indexing, Timeline and image transfer, independent Ruby and Cove plans, and isolated expansion. All 69 production tests passed. The maximum deep scan found every record and checked 389,464,064 columns in 1 h 21 min 59 s with zero issues.
- **Implemented with narrower evidence** — saved search in additional managed dimensions shares the Overworld reader. Modded structure formats and every combination of planning tools have not been exhaustively tested.
- **Compatibility limits** — the index preserves historical state for inspection. It cannot safely infer the meaning of unknown databases, recreate absent source images or restore obsolete job execution. Use the separate supported protection and project migration commands on a backup. Saved scans see the last stored state and may include intentional edits.

The earlier sections below record what changed in previous builds. For new packs, verify representative custom structures and world-height assumptions before relying on discovery or health checks.

### V1.24 handoff

Production build `v253.125.78.0` targets Java 25 and Minecraft 26.4.1. [Validation and limits](../release-evidence/v1.24/) cover all 68 automated tests, a changed floor block outside the quick sample and a Minecraft client. No configuration, save or packet format migration is required. Client and server should both use V1.24 for the new selection action. The current survey stores one classification byte per canvas chunk for this session. Its results describe saved state at read time. Recheck after edits or protection changes. Future testing should include large custom structure packs and interrupted scans.

### Terrain and compatibility

Use Pregen, Rewipe and Restore to Vanilla as distinct operations. Use impacts and confirmation tokens on copies before replacing terrain. The historical 26.2 campaign verified recovery from saved copies. For seed-based regeneration the [offline RegionJob](../runtime-src/src/main/java/net/oceancanvas/v2/RegionJob.java) stages a new world from a trusted archive, removes the selected region in that copy and applies the vanilla or rewipe mask. Review the replacement coordinates and keep the source backup. A snapshot restore alone does not validate seed-based regeneration. No changes to the save schema or packet layout were required in V1.22. The generation and recovery classes match V1.21 after normalizing the embedded version. The forecast, health telemetry and manager command are new or changed.

The [exterior comparison](../release-evidence/v1.22/README.md) includes parallel vanilla controls and ordered samples. Vanilla itself varies across processes. The Ordered launch files constrain the background worker count. They do not promise identical block placement for every seed, request order or mod pack.

## OceanCanvas V1.21 for Minecraft Java 26.4.1

[Download JAR](https://github.com/trim316/OceanCanvas/releases/download/v1.21/oceancanvas-26.4.1-v253.125.75.0.jar) | [Install and commands](../release/v1.21/README.md) | [Test evidence](../release-evidence/v1.21/README.md)

Use Java 25, Fabric Loader 0.20.1 and Fabric API 0.170.0+26.4.1. Back up the stopped world and test upgrades on a copy. A new native server needs a size setting such as `-Doceancanvas.newSize=4000`. Press **M** or use **/ocmap**.

This version adds portable Timeline history and journal screenshots, imports classic workspace records and updates native generation and rendering for 26.4.1. The 4,000 and 20,000 block runs finished in 2 min 54 s and 1 h 11 min 44 s. Both passed disk audits.

## V1.21 validation and limits

Build v253.125.75.0 comes from [0697aab](https://github.com/trim316/OceanCanvas/commit/0697aab00c87ace905678bbe0a75fbdcd5472b8b). [Download evidence](https://github.com/trim316/OceanCanvas/releases/download/v1.21/OceanCanvas-V1.21-evidence.zip).

| Overworld width | Full, lit chunks | Time through completion receipt |
| --- | ---: | ---: |
| 500 | 1,024 | 17.240 s |
| 4,000 | 62,500 | 2 min 54.025 s |
| 5,000 | 98,596 | 5 min 18.125 s |
| 20,000 | 1,562,500 | 1 h 11 min 44.208 s |

These dedicated server measurements used seed 4182026, Java 25, a 5 GiB heap, ten active processors, view and simulation distances of two, the overnight profile and vegetation enabled. Times exclude startup and the independent disk audit. Performance depends on hardware and competing disk activity.

The maximum save passed checks across 400 million columns. The audit checked coordinates, ocean cells, four heightmaps and lighting. It excluded 1,199,179 obstructed or structure columns from the open-water sky profile. A separate restart found a monument and shipwreck, checked water, sand and biome, and verified protection, stale revision refusal and unlock. A smaller live recovery restored Ruby without changing Cove. Both dimensions retained their blocks after restart.

Client tests covered independent planning layers, expansion forecasts, Timeline transfer, a reference original and a journal screenshot. The migration test imported four historical workspace records. Test upgrades on copies. Unknown schemas, missing originals and arbitrary third-party databases are outside this evidence.

## Follow-up certification

[Current evidence and reproduction steps](../release-evidence/v1.21/recertification/README.md) cover guardian spawning, controlled exterior generation, power loss, disk exhaustion and simultaneous maximum-scale generation. Studio and Ruby completed in 2 h 48 min 17 s on the same server and both passed restart and full save audits. Exterior comparisons matched at all eight positions using the same request order and one generation worker. Parallel trials showed differences in individual blocks and some heightmaps. Cross-schedule identity remains unverified.

## Historical restoration

The separate Minecraft 26.2 campaign completed all 62,500 chunks and passed a clean restart. This is a mixed-version recovery result. Checkpoint 409 at index 28,191 came from 259de0be. The [placement backport](https://github.com/trim316/OceanCanvas/commit/b8d3184927400ef938dd187590792a4a0b8fe1f2) suppresses gravity and golem pattern checks during partial snapshot writes. The controller authenticated the parent manifest, retained the parent payload and resumed at the same cursor with the existing verifier. The old flattener is separate from V1.21 native generation.

| Checkpoint | Phase | Verified progress |
| --- | --- | --- |
| [410](https://github.com/trim316/OceanCanvas/actions/runs/51185212853) | RESTORE | 28,241 / 62,500 |
| [411](https://github.com/trim316/OceanCanvas/actions/runs/51190176669) | RESTORE | 37,192 / 62,500 |
| [412](https://github.com/trim316/OceanCanvas/actions/runs/51224412750) | RESTORE | 46,085 / 62,500 |
| [413](https://github.com/trim316/OceanCanvas/actions/runs/51255771620) | RESTORE | 54,891 / 62,500 |
| [414](https://github.com/trim316/OceanCanvas/actions/runs/51289692215) | FINAL | 62,500 / 62,500 |
| [415](https://github.com/trim316/OceanCanvas/actions/runs/51322968307) | COMPLETE | 1 / 1 |

# Release reconciliation for Minecraft Java 26.2

## V1.20 for Minecraft Java 26.2

[Installable JAR](https://github.com/trim316/OceanCanvas/releases/download/v1.20/oceancanvas-26.2-v253.125.74.0.jar) | [Studio ZIP](https://github.com/trim316/OceanCanvas/releases/download/v1.20/OceanCanvas-Studio-26.2.zip) | [Commands](https://github.com/trim316/OceanCanvas/blob/v1.20/release/v1.20/README.md) | [Evidence](https://github.com/trim316/OceanCanvas/tree/v1.20/release-evidence/v1.20)

Build v253.125.74.0 from b31ab657363030474a33bb738e42bf7e7662bc84. Back up the stopped world, data packs and local references. Replace the old JAR in the client and server mods folders. Use Java 25, Fabric Loader 0.19.3 and Fabric API 0.157.0+26.2. Open **M** or **/ocmap**.

In the dimension you want to expand, choose **Projects > Grow / files**. Enter west, north, east and south additions in blocks. Select **Preview**. Check the new, retained and locked counts, free space and time estimate before choosing **Queue** and confirming. Restart with the same settings. Keep a separate backup.

The exact JAR completed fresh 500, 5,000 and 20,000 block Overworld runs in 21.210, 323.919 and 4,356.812 seconds through the completion receipt. The 20,000 run passed the full 1,562,500-chunk disk audit. Generation can delay server ticks. Avoid competing disk transfers during generation.

### Reconciliation with the original seven priorities

Compared with [the original roadmap](https://github.com/trim316/OceanCanvas/blob/0af865b/docs/roadmap.md) and the production acceptance ladder. The earlier evidence ledger below records the individual validation scopes.

| Priority | Current implementation and evidence |
| --- | --- |
| Physical health | Interactive sampling, classifications, protection-aware repair and recovery. The V1.20 offline audit covers every saved chunk. Interactive terrain sampling remains limited to available chunks. |
| Adaptive pregen | Scheduling, reports, telemetry, job budgets and recovery remain in place. Fresh V1.20 ladder passed. The earlier 4,000 measurement of 222.127 s and V1.19 dual run of 9,944.066 s remain historical measurements. |
| Reference planning | Image alignment, A/B replacement, clipping, geometry tools and V1.19 exact-copy recovery. Re-encoded or absent files need manual replacement. |
| Blueprint and analysis | Image, path and volume overlays plus loaded-terrain analysis. Earlier renderer and hydrology evidence retained. Arbitrary combinations of guides and terrain are unverified. |
| Organization | Project and region hierarchy, checklists, dependencies, snapshots, policy provenance and recovery. Archived unknown fields are searchable. Only recognized semantics are activated. |
| Atlas and portability | Atlas, Timeline, SVG, HTML and current project plus planning sheet transfers. V1.20 imported a multi-sheet package. Separate backups are needed for the full timeline, terrain and player-local media. |
| Expansion | Asymmetric boundaries and independent dimension previews. V1.20 adds saved throughput estimates and tests restart, client display and queue isolation. |

No required schema change. Existing saves load with no timing sample. Optional rate-v1 files are local to each secondary dimension. No network field was added. The historical radius controllers test an earlier implementation independently of these release measurements.

## V1.19 for Minecraft Java 26.2

[Installable JAR](https://github.com/trim316/OceanCanvas/releases/download/v1.19/oceancanvas-26.2-v253.125.73.0.jar) | [Studio ZIP](https://github.com/trim316/OceanCanvas/releases/download/v1.19/OceanCanvas-Studio-26.2.zip) | [Commands](https://github.com/trim316/OceanCanvas/blob/v1.19/release/v1.19/README.md) | [Evidence](https://github.com/trim316/OceanCanvas/tree/v1.19/release-evidence/v1.19)

Source 5b630c959c2c88e8c256286ebdc0ec325d2bbc78. Back up the stopped world, data packs and local references. Replace the old OceanCanvas JAR in the client and server mods folders. Use Java 25, Fabric Loader 0.19.3 and Fabric API 0.157.0+26.2. Press **M** or use **/ocmap**.

The release JAR generated two new 20,000 x 20,000 canvases concurrently in 9,944.066 seconds on a completed Overworld. Both saves passed the full chunk audit and reopened in Minecraft. Large jobs caused tick delays. Schedule them without players online.

Use **records archive** for searchable historical SavedData across two folder layouts, including unfamiliar schemas. Existing typed importers handle recognized records. Drop a backup folder into Planning to repair linked image originals and rebuild missing tiles from matching files, ZIPs or .oceanproject packages. Unknown jobs and policies remain inactive. Images need a surviving byte-identical copy.

## V1.18 for Minecraft Java 26.2

[Installable JAR](https://github.com/trim316/OceanCanvas/releases/download/v1.18/oceancanvas-26.2-v253.125.72.0.jar) | [Studio ZIP](https://github.com/trim316/OceanCanvas/releases/download/v1.18/OceanCanvas-Studio-26.2.zip) | [Commands](../release/v1.18/README.md) | [Evidence](../release-evidence/v1.18)

Source d3523d75368ca4c75b9c9e260c91cd7de16308a1. Install Java 25, Fabric Loader 0.19.3 and Fabric API 0.157.0+26.2 on client and server. Back up the stopped world and all data packs first.

V1.18 bounds sculk probes, adds a multi-sheet .oceanproject format, scopes visual expansion to the active dimension and protects raid, ticket and plan files against interrupted replacement. Version 1 packages remain readable. The server and client should match. The native terrain format is unchanged.

62 tests passed. Controlled V1.17 runs each reproduced 14 unsafe terrain reads. V1.18 produced zero. The two-canvas run included two restarts and completed in 10,207.618 seconds on development builds with the same guard. See the evidence for the exact build sequence and saved-data incident.

### Reconciliation with the seven original priorities

| Original priority | Implemented and exercised | Scope of evidence |
|---|---|---|
| Physical health | Loaded block and biome sampling, heatmap, repair preview, protected exclusions, diagnostics and trend history | V1.2 and later recovery fixtures. Offline save checks cover substantially more chunks than the interactive loaded scan. |
| Adaptive pregen | Profiles, adaptive queue, resource telemetry, ETA range, scheduling, resume, reporting and concurrent job budgets | V1.0 Overworld measurements, V1.17 parallel generation, V1.18 interrupted runs. Estimates vary by host. |
| Reference and drawing tools | Registration, clipping, image replacement, lasso, brush, boolean paths, Bezier handles, taper, parent links, scenarios and solo mode | Prior planning and migration fixtures plus V1.18 cross-world image transfer. No claim that every combination was exercised. |
| Blueprint and terrain analysis | Textured images, vector and volume guides, elevation, slope, shoreline, runoff and watershed tools, scales and stamps | Loaded terrain samples are advisory. V1.17 and V1.18 clients switched dimensions with identical object IDs. |
| Organization and recovery | Region inheritance, locks, archive, projects, dependencies, project checklists, history, snapshots and transfers | Earlier fault tests retained. V1.18 checks partial writes of tickets and raids. Unknown schemas and lost external assets remain outside automatic conversion. |
| Atlas and portability | Atlas feature registration, Timeline, static SVG and HTML, project packages and optional reference originals across managed dimensions | V1.18 transfers the current project and sheets. Terrain, full version history and player-local media require backup separately. |
| Expansion | Asymmetric bounds, named oceans, preflight counts, space estimates and per-dimension visual queueing | V1.18 tests Ruby queue isolation. ETA for secondary canvases remains unavailable without a measured rate. |

Historical handoffs below are preserved for provenance. Their old incomplete lists and build numbers refer to those milestones.

## V1.17 for Minecraft Java 26.2

[Installable JAR](https://github.com/trim316/OceanCanvas/releases/download/v1.17/oceancanvas-26.2-v253.125.71.0.jar) | [Studio ZIP](https://github.com/trim316/OceanCanvas/releases/download/v1.17/OceanCanvas-Studio-26.2.zip) | [Commands](../release/v1.17/README.md) | [Evidence](../release-evidence/v1.17)

Source c768cfb388314f35142c19f0421616edde315b4c. Install Java 25, Fabric Loader 0.19.3 and Fabric API 0.157.0+26.2 on client and server. Back up the stopped world and all data packs first.

| Scope | V1.17 result | Boundary |
|---|---|---|
| Planning | Independent sheets, references, Blueprint, Atlas promotion and scoped package imports. A live client switched Ruby → Cove → Ruby. | The project book stays shared. One planning sheet per package. |
| Migration | Schema 1 plan migration, packed Atlas stops, phase and milestone rows, editable blockers, and recovery from an archived V1.16 import. | Supported source schemas and intact archives only. |
| Generation | Studio and Ruby generated concurrently on the published binary in 9,413.318 s combined. Both saves passed full chunk audits and restart checks. | Two new 20,000-square canvases on a completed Overworld. Vanilla sculk read diagnostics are documented in the evidence. |

59 production tests passed. Secondary jobs share admission and checkpoint budgets. The structure template cache supports concurrent lookups. Planning sheets now carry an optional dimension key, absent for older Overworld sheets. Install matching versions on both sides and preserve all dimension data. Earlier sections below describe prior versions.

## V1.16 for Minecraft Java 26.2

[Installable JAR](https://github.com/trim316/OceanCanvas/releases/download/v1.16/oceancanvas-26.2-v253.125.70.0.jar) | [Studio ZIP](https://github.com/trim316/OceanCanvas/releases/download/v1.16/OceanCanvas-Studio-26.2.zip) | [Commands](../release/v1.16/README.md) | [Evidence](../release-evidence/v1.16)

Source cdf531c5ac5c9907d600b70aeba3681482fb0ee5. Install Java 25, Fabric Loader 0.19.3 and Fabric API 0.157.0+26.2 on client and server. Back up the stopped world and all data packs first.

The shared project book now tracks dimension identity across Atlas, Timeline and portable records. Existing entries default to the Overworld. Keep the complete backup and use matching V1.16 clients. Storage adds optional dimension keys to entries and frames, plus local visit folders per ocean. No terrain format or generation changes.

57 automated tests passed. Minecraft fixtures cover identical coordinates in Ruby and Cove, duplicate suppression, a headless region checkpoint, and an in-game Ruby Atlas export. Earlier generation and storage evidence retains its original build identity. Limits include the shared 32-frame history, loaded-only surveys, Overworld planning layers and recognized historical schemas. Separate dimension planning layers and simultaneous maximum workloads have no certification.

## V1.15 for Minecraft Java 26.2

[Installable JAR](https://github.com/trim316/OceanCanvas/releases/download/v1.15/oceancanvas-26.2-v253.125.69.0.jar) | [Studio ZIP](https://github.com/trim316/OceanCanvas/releases/download/v1.15/OceanCanvas-Studio-26.2.zip) | [Commands](../release/v1.15/README.md) | [Evidence](../release-evidence/v1.15)

Source c561d1d59f4c48da1e57aeddf0ef24c15a3ca580. Install Java 25, Fabric Loader 0.19.3 and Fabric API 0.157.0+26.2 on client and server. Back up the stopped world and all data packs first.

| Scope | Verified | Limits |
|---|---|---|
| Studio | 20,000 square in 4,450 s, saved chunk audit and final JAR restart | Timed on an earlier V1.15 build with the same scheduler. Peak delay 72.45 s with a 120 s watchdog. |
| Named canvases | Two independently generated dimensions, retained expansion, region locks, in-game selection and isolated recovery | OceanCanvas data packs only. No simultaneous maximum-scale certification. |
| Policies | Inherited protection and quiet flags, restart, blocked unlock and explicit release | Quiet applies to future managed structures. |
| Migration | Historical task links, checklist updates, V1.14 reimport and local image lookup | Only supported schemas and available source files. |

## V1.14 for Minecraft Java 26.2

[Installable JAR](https://github.com/trim316/OceanCanvas/releases/download/v1.14/oceancanvas-26.2-v253.125.68.0.jar) | [Studio ZIP](https://github.com/trim316/OceanCanvas/releases/download/v1.14/OceanCanvas-Studio-26.2.zip) | [Commands](../release/v1.14/README.md) | [Evidence](../release-evidence/v1.14)

Source 2772fff67950099e38633ffdcdf1882559274d94. Java 25, Fabric Loader 0.19.3, Fabric API 0.157.0+26.2. Use matching versions on both sides. The Studio pack is unchanged from V1.13. Back up the stopped world including datapacks. Earlier sections document historical releases.

| Scope | Implemented and tested | Limits |
|---|---|---|
| Studio generation and expansion | Dedicated bounds, lock file, adaptive ticket queue, pause, restart, resume and expansion. 500 square to 890 square in the fixture. Disk audit covered 1,834 eligible chunks. | Two supported ocean dimensions. Studio shares the server, seed, initial size and structure configuration. No independent Nether, End or arbitrary registry support. |
| Studio protection and recovery | In-game lock preview and confirmation, protected transfer refusal, three-file rollback, retry and entity restore with duplicate refusal. Overworld control block survived. | Locks are management exclusions. They do not disable vanilla loading, player edits or adjacent generation. Same-world trusted ZIP and loaded complete groups required. Players share inventories between dimensions. |
| Atlas | Registered a loaded biome and verified deduplication. Includes structure starts, sampled landforms and built plan bookmarks. | Landform and built-plan branches need dedicated fixture coverage. No exhaustive offline catalog or mod-specific feature interpretation. |
| Existing roadmap | V1.0 benchmarks and V1.12 storage fault evidence retained with their original identities. V1.13 planning and migration evidence retained. | No 20k Studio certification. Advanced external asset reconstruction, arbitrary legacy schema conversion, more general inherited policies and unified cross-dimension project history remain open. |

Studio stores state-v1 and protected.regions in oceancanvas-native/studio. Preserve those with the dimension and restore them together from a consistent backup. New Studio actions use the manager command channel. Avoid downgrading after expansion.

## V1.13 for Minecraft Java 26.2

[Installable JAR](https://github.com/trim316/OceanCanvas/releases/download/v1.13/oceancanvas-26.2-v253.125.67.0.jar) | [Optional Studio data pack](https://github.com/trim316/OceanCanvas/releases/download/v1.13/OceanCanvas-Studio-26.2.zip) | [Commands](../release/v1.13/README.md) | [Evidence](../release-evidence/v1.13)

Source 7d56e0d1b91bcae33ef586115a58752e20aba92a. Install matching builds on both sides. Java 25, Fabric Loader 0.19.3 and API 0.157.0+26.2. Back up the stopped world before upgrading. Earlier headings record historical scope.

| Original area | Delivered and checked | Boundary |
|---|---|---|
| Task relationships | Direct workspace import, upgrade of a V1.12 import, repeat-safe link restoration, completion and cycle checks. Project packages remap all prerequisite IDs. | Compatible workspace schemas only. New project JSON adds extraNeeds. No downgrade after editing. Package remapping for multiple prerequisites has no dedicated multiplayer round trip. |
| Complex planning | Client/server subtraction preserved a courtyard as four editable parts. Unit tests checked islands, nested islands and multiple holes. | Integer vertices and simple input contours. The result is a group of parts. No general curved mesh or single editable hole primitive. |
| Watershed and drainage advisory | Client ran the spill solver and switched layers. Random grids checked runoff conservation. | Loaded samples only. Open boundaries, no dynamic water or erosion model. |
| Additional canvases | Optional Studio dimension generated and persisted independently of the Overworld. A sampled exterior matched section states, biomes, light and heightmaps. | Studio uses the initial square on demand. Manager operations, expansion, recovery and pregen remain Overworld-only. Arbitrary dimension sets and independent per-dimension policies remain open. |
| Prior generation and recovery | Prior V1.0 scale measurements and V1.12 fault tests retained with their original build identities. | No V1.13 scale recertification. Arbitrary historical schemas, external asset restoration, complete feature catalog and broader policy inheritance remain open. |

## V1.12 for Minecraft Java 26.2

[Download the JAR](https://github.com/trim316/OceanCanvas/releases/download/v1.12/oceancanvas-26.2-v253.125.66.0.jar) | [Install and use](../release/v1.12/README.md) | [Test evidence](../release-evidence/v1.12)

Source e05c5d6a2daa6be556d993a6bef3628c0c471bed. Use Java 25, Fabric Loader 0.19.3 and Fabric API 0.157.0+26.2 on both sides. Back up the stopped world. This update adds redundant file journals and optional edition files. It introduces no generation, network or configuration changes. Earlier sections describe their original release scope.

[Minecraft recovery test](https://github.com/trim316/OceanCanvas/actions/runs/50303138112) passed on the released binary. After a virtual power cut immediately before commit, a full filesystem blocked rollback without changing the target region. Once space was available, Minecraft restored five files and verified the original stone block. Physical host outages and drive loss are untested.

| Original deliverable | Reconciliation through V1.12 | Limits and next work |
|---|---|---|
| Overworld canvas and scale | Validated on the original V1.0 generation build. 4,000 square in 222.127 s and 20,000 square in 4,148.236 s. Interrupted maximum expansion validated in V1.6. | Reference timings only. No new 20k run on this binary. Multiple canvases and dimensions deferred. |
| Vanilla exterior, ocean ecology, lighting, heightmaps and persistence | Prior generation checks retained. V1.7 and V1.8 added configurable ocean structure placement and sampled piece checks. | Limited to supported structure types and tested seeds. Custom settings have no performance guarantee. |
| Graphical manager, protection, health and pregen | V1.1 and V1.2 in-game controls and diagnostics, later lock inheritance, scheduling, restoration and rewipe. | Partial. Whole-region locks may overprotect. No general policy inheritance or automatic repair of arbitrary modded terrain. |
| Planning, reference, Blueprint and analysis | V1.3 through V1.10 cover image registration, solid volumes, simple polygons, scale and sampled runoff. | Partial. General meshes, complex polygon holes and full hydrology remain open. |
| Projects, Atlas, Timeline and portability | V1.4 through V1.6 include history, export, project packages and expansion planning. | Partial. No exhaustive natural-feature catalog, external asset reconstruction or full imported world history. |
| Legacy conversion | V1.8 through V1.11 native imports retained. V1.12 adds reversible scalar edits, nested route data, revision export and direct decoding. All 16 source files in the test stayed byte-identical. | Partial. Some fixtures are schema-only. Additional dependencies remain in the records view. Only the first drives native tasks. No automatic execution of old pipelines. |
| Live recovery | V1.9 through V1.11 terrain, structure, tick, entity and online inventory evidence retained. V1.12 tests missing or damaged backup data, blocked writes and journal retry. | File scope only. No replacement for offline backups or guarantee against physical storage loss. See test report for exact fault model. |

## V1.11 for Minecraft Java 26.2

[Download the JAR](https://github.com/trim316/OceanCanvas/releases/download/v1.11/oceancanvas-26.2-v253.125.65.0.jar) | [Installation and commands](../release/v1.11/README.md) | [Minecraft tests](../release-evidence/v1.11)

Source cfff18158babd4c58c75259c6c2c7923785836bd. Install on client and server. Back up the stopped world first. Earlier releases below describe their original scope.

| Capability | Verified | Limits |
|---|---|---|
| Live terrain and structure recovery | Fixed 16-chunk cap removed. Verified 25 chunks with independent comparison. | Loaded chunks, heap, server tick time and complete groups constrain batch size. |
| Mobile entities | Restored original UUID, refused duplicate and verified saved pig. | No global relationship or cross-world reconciliation. |
| Player recovery | Online inventory, equipment and Ender chest saved. | Requires the same online UUID and closed menus. |
| Interruption recovery | Forced JVM exit before commit for terrain, entities and player inventory. All rolled back on restart. | File-level scope. No power-loss certification. |
| Historical records | Converted a fixture with all 16 store types into searchable JSON lines and imported a historical lock. | Some fixture stores contained only schema fields. Legacy-only fields remain read-only. |

## V1.10 for Minecraft Java 26.2

[Download the JAR](https://github.com/trim316/OceanCanvas/releases/download/v1.10/oceancanvas-26.2-v253.125.64.0.jar) | [Installation and commands](../release/v1.10/README.md) | [Minecraft verification](../release-evidence/v1.10)

Source 463d446891142f2149a838929c99f169e4dc60f4. Back up the stopped world. Install on client and server. The sections below describe earlier releases.

| Feature | Verified in V1.10 | Limits |
|---|---|---|
| Live recovery | Restored shipwreck pieces, references, inventory and both tick queues across restart. Rejected split structure, split chest and stale token. | Trusted same-world backup and complete groups of up to 16 loaded chunks. Excludes mobile entities and player inventories. No crash-atomic rollback. |
| Legacy workspace | Imported six records across three historical stores with original-file archive and link checks. | First dependency retained. Auxiliary evidence and pipeline stores preserved as archives. External assets stay separate. |
| Planning | Applied scale, self-crossing detection, subtraction and intersection passed in Minecraft. Earlier union, lens and Blueprint checks retained. | One simple contour with block rounding. |

## V1.9 for Minecraft Java 26.2

[Download the JAR](https://github.com/trim316/OceanCanvas/releases/download/v1.9/oceancanvas-26.2-v253.125.63.0.jar) | [Installation and commands](../release/v1.9/README.md) | [Minecraft verification](../release-evidence/v1.9)

Source 606ed8100dcb8f18bc0e90efadb5e27c630cbd10. Back up before installing the same version on server and client. Earlier milestones reflect their respective builds.

| Scope | V1.9 verification | Limits |
|---|---|---|
| Live terrain transfer | Four full chunks in both directions, including biome cells and all four saved heightmaps. Adjacent control unchanged. | 16 loaded chunks per command. Matching source backup required. No live structure, inventory or tick transfer. |
| Legacy migration | Project, milestone, terrain state and lock fixture passed restart. V1.8 planning migration retained. | Supported native SavedData only. Whole-region protection for legacy modified and vanilla terrain. |
| Planning | Polygon union and registration magnifier passed Minecraft interaction checks. Saved structure bookmark and deduplication verified. | Single contours. Apply scale and crossing checks compiled. Catalog reads loaded structure starts only. |

## V1.8 for Minecraft Java 26.2

[Download the JAR](https://github.com/trim316/OceanCanvas/releases/download/v1.8/oceancanvas-26.2-v253.125.62.0.jar) | [Install and commands](../release/v1.8/README.md) | [Minecraft tests](../release-evidence/v1.8)

Source bb6401ff25f8fa7ae7cc4ba065b1ffbdb13759fc. Install on client and server. Back up the stopped world before upgrading. Earlier milestones below describe their own release.

| Capability | Verified scope | Remaining limits |
|---|---|---|
| Scheduling | Persistent one-shot and recurring saves and loaded health scans, cancellation and restart | No unattended destructive operations or arbitrary command chains |
| Live terrain | Confirmed single-chunk canvas block replacement with a 4,096-block cap and change log | Full seed regeneration and biome replacement still require a stopped copy |
| Structure distribution | All five types observed across V1.7 and additional fixtures. Four new grid runs passed piece-reference checks | Sampled seeds and bounds only |
| Historical data | Schema 1 planning fixture upgraded with ID conversion, backup and restart | Other historical stores and external links remain outside migration |
| Planning | In-game scale outlines, distance and time estimates, cursor square and draft stamp | Registration lens compiled. Dedicated lens and polygon interaction tests remain open |

## V1.7 for Minecraft Java 26.2

[Download the JAR](https://github.com/trim316/OceanCanvas/releases/download/v1.7/oceancanvas-26.2-v253.125.61.0.jar) | [Install and upgrade](../release/v1.7/README.md) | [Minecraft tests](../release-evidence/v1.7)

Source a837d06adcc8a5f045e1425788288607394974cf. Install the same version on client and server. Back up the stopped server before upgrading. Keep all native metadata and avoid downgrading.

| Scope | Latest evidence | Limits |
|---|---|---|
| Structure rules | Five ocean types with per-zone chance, spacing, separation, salt, exclusion and priority. Cold ruin observed in the permitted zone. | Warm ruins and ocean portals need dedicated validation. No arbitrary registry list. |
| Recovery and automation | Confirmed copy with disjoint rectangles, expansion mask checks and automatic pregen, verification, save and report. Vanilla and rewipe passed independent disk checks. | Complete chunks with readable surrounding data only. No live replacement, general scheduling or crash certification for new workflows. |
| Blueprint | In-game island with ten solid faces. Closed-area polygon operations compiled. | Simple contours. Boolean editing awaits interaction testing. |
| Scale and earlier features | Retain the previous measurements and limitations below where unaffected. | No scale claim for custom grids. Historical database migration, exhaustive feature catalog, full hydrology and multiple dimensions remain open. |

### Historical V1.6 evidence

## V1.6 reconciliation against the original roadmap

[Install build 26.2-v253.125.60.0](../release/v1.6/README.md) | [Minecraft evidence and limitations](../release-evidence/v1.6) | [Published assets](https://github.com/trim316/OceanCanvas/releases/tag/v1.6)

Source f9ce775ed2b92578e11158a4650cf55fb386af1c. All 48 automated tests passed. A forced JVM stop during the second expansion recovered at the same operation ID. The run reached 20,000 by 20,000 and verified all 1,557,868 newly eligible chunks in 4,281.264 seconds after restart. A subsequent independent disk audit passed. The final JAR reopened the completed save. The evidence distinguishes the scale build from the later client and archive changes.

This historical table describes V1.6. See V1.7 above for changes. Original feature descriptions remain for traceability.

| Original scope | Current delivery and evidence | Remaining scope |
|---|---|---|
| Core creation and scale | V1.0 square benchmarks retained. V1.6 maximum restart expansion audited. | No guarantee across hardware. Preserved vanilla strips can remain. |
| Terrain, structures and safety | V1.0 exterior, vegetation, guardian, loot and physical recovery evidence. Configurable monuments and shipwrecks. | General structure policy and exhaustive seam integrity remain partial. |
| Terrain recovery | Copy-based vanilla restore and rewipe on full original regions. Backup validation and explicit confirmation. | Arbitrary chunk-shaped replacement, live replacement and historical database migration are incomplete. |
| Physical health | In-game chunk and region selection tests. Nearby, selected, all-grid and cancellation controls. Diagnostics classify skipped samples. Offline full target audit. | Online mode does not load absent chunks. No autonomous repair of edited terrain. |
| Adaptive pregen | Existing admission limits, pause and restart. Added live tick, heap, GC, throughput and observed ETA range. | Long-lived workflow queue, automatic job chaining and calibrated confidence intervals remain open. |
| Regions and projects | Selection algebra, folders, archive lock inheritance and explanation, named project links, checklist and Timeline. Lock and joint tests passed. | Policy inheritance beyond archive locks and general project database migration remain open. |
| Planning and reference | Four-point piecewise affine warp, image bundles, cross-path endpoint constraints, brushes, snapping, taper and profiles. Warp and transfer exercised in Minecraft. | Arbitrary warp meshes and general polygon Boolean operations remain open. |
| Blueprint and analysis | Existing textured overlays and vertical guides. Added sampled D8 runoff, basin colors, route-following section, cut/fill and coast comparison. | No solid volume editor or full hydrology simulation. Analysis is limited to loaded samples. |
| Atlas and history | Local visited-region filtering, linked photos, SVG, JSON and standalone HTML exports. Minecraft gallery and export verified. 32 shared frames. | No exhaustive natural-feature catalog or imported lock, terrain or photo history. |
| Portability | Optional original image bundle, segmented metadata transfer and remapped links. Tested 51 paths with an image. | Bounded packages. Client originals remain optional. |
| Expansion | Two successive expansions, safety exclusions, target-mask validation and interruption recovery. | Multiple independent canvases and dimensions remain deferred. No power-loss certification. |

Upgrade the client and server together. Manager and project channels changed. Archive zones use ! and / in the existing zone file and physical locks remain authoritative. Visits and pictures stay under the client journal. The creation format and expansion masks are unchanged. Back up before upgrading and avoid downgrading. Next work should prioritize protected arbitrary-selection recovery and durable workflow orchestration with independent backups.

## V1.5 for Minecraft Java 26.2

[Download V1.5](https://github.com/trim316/OceanCanvas/releases/tag/v1.5) | [Installation and controls](../release/v1.5/README.md) | [Minecraft validation](../release-evidence/v1.5)

Build 26.2-v253.125.59.0 adds **M → Projects → Grow / files**. Update both ends for the new project protocol. Back up before expanding. Preserve the original startup width and all expansion receipts. Existing chunks can leave vanilla strips. Portable JSON carries project records and eligible planning metadata. Image files travel separately.

All 42 tests passed. In Minecraft the 320-chunk addition took 12.228 seconds. Cross-world transfer and the saved boundary audit passed. Next work includes repeated expansion, forced-interruption tests and larger project packages.

## V1.4 for Minecraft Java 26.2

[Download V1.4](https://github.com/trim316/OceanCanvas/releases/tag/v1.4) | [Installation and controls](../release/v1.4/README.md) | [Minecraft validation](../release-evidence/v1.4)

Open **M → Projects** for shared checklists, dependencies, journal entries, geographic bookmarks, Atlas exports and the last 32 Timeline frames.

## V1.3 for Minecraft Java 26.2

[Download V1.3](https://github.com/trim316/OceanCanvas/releases/tag/v1.3) | [Installation and controls](../release/v1.3/README.md) | [Minecraft validation](../release-evidence/v1.3)

Update both client and server. Press **M** and choose **Planning** to draw shared routes, register local images, study loaded terrain and display Blueprint guides.

## V1.2 World Health

[Install and operate](../release/v1.2/README.md) · [Validation](../release-evidence/v1.2)

Build 26.2-v253.125.56.0 adds a versioned health snapshot to the Control Center, server-side diagnostics and recovery actions. Update both ends. Existing region and creation formats are unchanged. The heatmap samples nearby loaded chunks and resets on restart. Independent scale audits remain separate.

## V1.1 Control Center

[Install and operate](../release/v1.1/README.md) · [Validation](../release-evidence/v1.1)

26.2-v253.125.55.0 adds a versioned map protocol, named region groups and server-authoritative batch actions. Match the client and server versions. Zone names live in zones.regions beside the unchanged protected.regions. No generation or checkpoint format changes. Grouping is independent of protection.

## V1.0 integrated engine status

[Integrated Fabric mod and guide](../release/26.2-v253.125.54.5/README.md) | [Measured diagnostics](../release-evidence/native-54.5/README.md)

Build 26.2-v253.125.54.5 integrates the World Manager into the multiplayer client. Press M or use /ocmap. Operators can protect or unlock a region, pause and resume. Backup, multi-selection and copy-only regeneration use the same JAR with Minecraft stopped. Native generation runs through PregenManager.NativeJob. Leave the separate legacy postprocessor disabled.

The four fresh-world stages, disk checks, restart and client tests passed. The [V1.0 audit](../release-evidence/native-54.5/certification) passed all ten gates on the restored overnight copy. External tools and test harnesses were used for deployment and health checks.

## V1.0 feature inventory

Validated means implemented and validated in the stated scope. Unverified means implemented but unverified. Partial means partially implemented. Missing means unavailable in the active path. Deferred means intentionally deferred to the specified later release.

| Capability | Status | Evidence and gap |
| --- | --- | --- |
| Configurable generation | Partial | Validated for even centered widths 32 through 20000. Fixed floor and sea level. Mixed edge chunks tested at 500 and 5000. |
| 4k under ten minutes | Validated | 62,500 chunks in 222.127 seconds including save. |
| 20k under eight hours | Validated | 1,562,500 chunks in 4148.236 seconds including save. Fresh overnight run and independent save audit passed. |
| Vanilla exterior | Partial | All 4,663,296 exterior blocks and 96,768 biome samples in the instrumented mixed chunks were unchanged by the mask. Independent generation runs varied in decoration. |
| Terrain, ocean biomes, heightmaps, light and storage | Partial | All four stages passed disk checks. Open-water profiles exclude obstructed columns. Restart of a copy of the 20k world passed. |
| Natural vegetation | Validated | Opt-in vanilla seagrass, tall seagrass and kelp observed in the saved interior. Blank default retained. |
| Seed grids and per-type structure switches | Partial | Shipwrecks and monuments use vanilla grids. Disabled-monument test yielded zero monuments and four ships. Other ocean structures, per-zone rules and distribution controls remain missing. |
| Structure integrity, loot and guardians | Partial | Tested on a vegetated copy. Shipwreck treasure, seven player diamonds and monument repair survived restart. One new guardian spawned in five ticks. Border structures remain a limitation. |
| Protection of pregenerated chunks | Partial | Admission refuses unrelated saves. Resume rechecks existing FULL chunks. Existing-world conversion and arbitrary archived project masks are unsupported. |
| Region protection | Partial | protected.regions in the snapshot blocks both region jobs. Live structure repair checks loaded locks. No historical project lock migration. |
| Restore to Vanilla | Partial | Copy-only seed regeneration of a full region produced eight biomes. All 1,024 FULL chunks lit with heightmaps. Retained neighbor decoration, structure and POI seams remain unproven. |
| Rewipe to Canvas | Partial | Same restored region generated again with ocean palettes, FULL, lighting and heightmaps. No arbitrary selection or in-place support. |
| Preview and confirmation | Validated | Region tool binds operation, coordinates and snapshot to confirmation. Partial and protected targets and stale token rejected. Original archive unchanged. |
| Adaptive Pregen, watchdogs | Partial | Ticket, age, heap, tick, storage and progress limits active. Four profile ceilings, pressure and recovery tests. Lacks durable learned rates, exact-mask queue and automation. |
| Quiet and custom live profile behavior | Unverified | Unit coverage for admission. Overnight and balanced used in live jobs. |
| Pause, resume, interrupted recovery | Partial | Paused, drained, resumed, stopped and recovered the same 500-block job. Save audit passed. Forced JVM termination and restart passed. Hardware power loss remains untested. |
| Optional visualization independence | Validated | Dedicated server ran with Fabric API and OceanCanvas only. No dependency on the historical map UI. |
| Migration and compatibility | Partial | Older default checkpoint bytes preserved. Changed settings rejected. No schema 2 to 3 project import. Archive tools require trusted input. |
| Installable binary and commands | Validated | Tested local JAR and server guide linked above. |
| Production diagnostic receipt | Partial | Native receipts and logs are published for all four worlds. OC-R010 passed on restart. |

## Later releases and disconnected work

| Release | Status | Historical functionality to reconnect and remaining work |
| --- | --- | --- |
| V1.1 | Validated for native region management | Control Center, Mod Menu routing, coordinate and scattered selection, Inspector, named zones, batch protection rules, zoom and live refresh. Whole regions only. Terrain generation rules stay world-wide. |
| V1.2 | Validated for the documented native scope | Physical scan, heatmap, failure trends, reports, read-only fallback and previewed metadata and selective structure recovery. No unattended physical rollback. |
| V1.3 | Delivered with limits | In-game vectors, tiled references, registration, relinking, study and Blueprint projection. Nonlinear warps, linked paths across objects, full watershed simulation and solid volumes remain open. |
| V1.4 | Delivered with limits | Project hierarchy, dependencies, stages, journal, pins, region Atlas, SVG/JSON, metadata history, comparison and restore. Persistent exploration, linked galleries and terrain imagery remain open. |
| V1.5 | Delivered with limits | Asymmetric restart expansion, chunk eligibility, local forecasts and .oceanproject transfers. One Overworld canvas. Prior saved strips remain. No bundled images or world history. |

## Save and integration handoff

The optional generation-rule byte extends creation identity only when defaults change. Region operations use vanilla.regions and regenerate.pending. The optional protected.regions file applies to completed worlds. No project or network migration ships here. Retain old archives. Reconnect protection, actual partial-edge handling and structure seam reconciliation before promoting a permanent world. Keep the original targets below as historical requirements.

---

# Ocean Canvas — Authoritative Roadmap

> **Cross-chat source of truth.** Read this before major Ocean Canvas work. Important product requirements, architecture decisions, compatibility/migration rules, current implementation state, known risks, validation status, and next work belong here rather than only in chat history.

## Product identity and UI rule
Ocean Canvas is a Minecraft world-planning, generation-management, safety/recovery, and project-control platform for building very large handcrafted worlds over years. The player creates the world; Ocean Canvas measures, visualizes, organizes, analyzes, warns, compares and guides rather than automatically designing terrain. The **Ocean Canvas map/control center is the canonical UI**. Commands may remain power-user equivalents, but ordinary functionality should be available from the map. Mod Menu routes into the same control center. World/server-affecting changes are server-authoritative; purely visual client preferences may remain client-side.

## Canonical terrain operations
- **Pregen** — generate/prepare selected chunks using Ocean Canvas processing.
- **Rewipe** — return selected chunks to the Ocean Canvas blank-ocean state. This replaces old Reset/Reclear/destructive-Unprotect wording.
- **Restore / Restore to Vanilla** — regenerate selected chunks from the original seed and vanilla generator. Confirmations must explicitly warn that player modifications are replaced.
- Prefer internal concepts `PREGENERATE`, `REWIPE_TO_CANVAS`, `RESTORE_TO_VANILLA`; legacy `reset` / `region-reset` job IDs stay readable for migration.

## Foundational state model
Never conflate Terrain (`VANILLA`, `CANVAS`, `CUSTOM_OR_MODIFIED`, `UNKNOWN`), Generation/job (`UNGENERATED`, `QUEUED`, `PROCESSING`, `COMPLETE`, `RETRYING`, `ERROR`, `SKIPPED_OR_PROTECTED`), and Project (`UNASSIGNED`, `RESERVED`, `TERRAIN_CONSTRUCTION`, `DETAILING`, `COMPLETE`, `ARCHIVED`). Pregen/Rewipe/Restore must not silently change project stage.

## Safety / longevity
Metadata or planning-asset failures must not unnecessarily make Minecraft terrain inaccessible. Recovery/read-only fallback remain required. Destructive operations need impact previews and explicit confirmation. Protected/Archived areas cannot be silently changed. Restore must be genuine vanilla regeneration, never relabeled Rewipe. Keep lightweight Ocean Canvas project snapshots separate from full world backups. Long-term compatibility across Minecraft/Ocean Canvas versions is first-class. Missing/corrupt planning images must never prevent world load. Do not describe groundwork as production-complete.

# Implemented lineage through v55
- **v34** platform/Health/Expansion/template/performance persistence groundwork.
- **v35** exact-mask map-region Pregen + numeric bounds.
- **v36** unified map control center + server-authoritative config sync; Mod Menu routes into it.
- **v37** canonical Rewipe terminology + experimental Restore-to-Vanilla regeneration path.
- **v38** explicit terrain-state tracking, planning persistence, Inspector foundation, Archive locks.
- **v39** Project/Planning/Inspector sync and map controls.
- **v40** first server-authoritative planning-vector editor.
- **v41** workspace notebook/scenarios, planning schema 2 styling/width/elevation/scenario/implemented fields, huge-image mip/tile store, terrain-analysis substrate, first Blueprint renderer.
- **v42** tiled reference images on map + cross-section analysis.
- **v43** exact reference transforms + vertical planning and Blueprint beacons.
- **v44** rotated reference pixels, 2/3-point registration, multi-point elevations, actual-vs-planned cross-sections.
- **v45** map-assisted registration, image-backed Blueprint mosaic, Sea/Slope/Contour analysis.
- **v46** direct image-pixel registration picking + arbitrary Sea Preview Y adjustment.
- **v47** reference asset recovery/replacement + exact in-world Rewipe/Restore preview geometry.
- **v48** View Preview In World round-trip, preview lifecycle cleanup, direct numeric Sea Y.
- **v49** in-world Return to Ocean Canvas key, Elevation Bands, analysis legends.
- **v50** precise planning vertex editor with insert/delete, numeric X/Z and 1/4/8/16-block grid snapping.
- **v51** direct draggable map vertex handles.
- **v52** smart snapping to nearby plan vertices and region edges/corners with visible target feedback.
- **v53** reversible Straight/Smooth paths using Catmull-Rom interpolation over the existing editable anchors; map and Blueprint share the same smoothing flag.
- **v54** first conservative Deep Canvas Health implementation, canonical Health tab, explicit-state contradiction scan, legacy-unverified classification, metadata-only safe repair.
- **v55** persisted Adaptive Pregen profiles (Quiet/Balanced/Overnight/Custom), learned benchmark display, profile-specific controller envelopes, and current authoritative test candidate.

The experimental Restore path still requires authoritative Minecraft/Fabric 26.2 runtime testing on copied/disposable worlds including structures, block entities, lighting, seams, save/reload, then Rewipe of the same restored area.

# Current planning/design state

## Reference images / Blueprint
Implemented: multiple tiled PNG/JPG reference assets, non-critical content-addressed local asset store, LOD/mip pyramid, map rendering, opacity/visibility/lock/transform, rotation derivatives, exact bounds, 2/3-point registration, world-point and direct image-pixel picking, asset relink/replace recovery, image-backed in-world sampled Blueprint mosaic, vector Blueprint guides, vertical target beacons, surface/fixed/sea/floating projection, operation Preview In World, View In World/Return to Map.

Still required: registration magnifier/thumbnail, optional controlled multi-anchor warping, missing-asset polish, continuous textured in-world tile projection after exact 26.2 render API is compiled and verified, reference revisions/A-B comparison/clipping masks.

## Planning geometry
Implemented: continent/coastline/mountain/river/lake/biome/forest/desert/road/border/city/landmark/freeform/text types; direct tracing; selection/rename/visible/lock/delete; width; scenario and implemented state; multi-point elevation profiles; numeric vertex editor; insert/delete; grid snapping; direct draggable handles; smart snapping to nearby planning vertices/region edges/corners; reversible Straight/Smooth Catmull-Rom rendering in map and Blueprint.

Still required: dedicated Bezier handles/modes, brush/lasso/rectangle authoring, add/subtract/intersect selection algebra, linked endpoints, planning hierarchy/parent-child UI, variable-width visual fills, advisory constraints, Focus/Solo mode.

## Terrain analysis
Implemented: cross-sections, actual-vs-planned elevation overlay, approximate travel-scale estimates, arbitrary Sea Preview Y, Slope, Contours, Elevation Bands, compact legends, loaded-terrain-only safety.

Still required: configurable layer opacity/band thresholds/contour interval, watershed/drainage advisory analysis, elevation/coastline deviation heatmaps, 3D planning volumes and richer vertical construction guides.

# v54 — Conservative Deep Canvas Health

## Implemented
- `OceanCanvasDeepHealthService` performs a read-only metadata integrity scan without force-generating chunks.
- Explicit terrain states are cross-checked against the processed seal.
- `STATE_MISMATCH`: an explicit intended `CANVAS` or `VANILLA` state exists but the anti-reprocessing processed seal is absent.
- `LEGACY_UNVERIFIED`: chunk was processed by an older Ocean Canvas version before explicit terrain-state tracking; its state is deliberately **not guessed**.
- **Repair Safe Metadata** only restores missing processed seals when an explicit intended terrain state already exists. It never changes blocks and never assigns inferred state to legacy chunks.
- New server-authoritative `health_request` / `health_response` feed.
- New first-class **Health** tab in the canonical map with scan, counts/findings and conditional repair.
- Power-user equivalents: `/oceancanvas health deep` and `/oceancanvas health repair-metadata`.

## Not complete yet
This is the first deep integrity layer, not a complete physical world verifier. Actual block/biome/structure sampling, selection/region/canvas physical scans, health heatmap, diagnostic codes, self-test, recurring-failure trends and physical targeted repair remain required.

# v55 — Adaptive Pregen profiles + learned benchmark

## Saved-data migration
`project_data` advances **schema 2 → schema 3** solely to persist `pregenProfile`; older saves default safely to `BALANCED` and are upgraded to current schema when saved.

Profiles:
- **Quiet** — low rate/queue ceiling and stricter tick target; prioritizes gameplay.
- **Balanced** — default/current conservative behavior.
- **Overnight** — larger safe queue headroom and looser healthy tick target while retaining hard heap/tick/queue pause conditions.
- **Custom** — uses configured `pregenChunksPerTick` as the adaptive ceiling and derives proportional queue targets.

All profiles retain heap-pressure pause, queue backpressure, measured tick-cadence control, asymmetric fast backoff/slower ramp-up, completion-rate learning and final drain logic.

The Health tab exposes the profile cycle so the map remains the canonical editor. Project sync carries profile and learned benchmark. Successful jobs continue persisting observed chunks/sec, learned tick time and preferred outstanding depth; Health displays the learned benchmark when available.

# Accepted full scope — IMPLEMENT, not merely brainstorm
All previously accepted scope remains required: temporary selections and multi-selection; selection algebra; region folders/groups/hierarchy and inheritance/provenance; Archive locking; Current Project/checklists/dependencies/stats/bookmarks; operation history/snapshots/diffs/world changelog; Recovery/read-only compatibility; deep physical Canvas Health/targeted repair/heatmaps/diagnostics; Adaptive Pregen v2 calibration/job queue/saved workflows/Run Overnight/reporting; reference-image planning/warping/revisions; rich vector hierarchy/linked geometry; scale simulator/rulers/buffers; vertical planning/cross-sections/contours/slope/sea/watershed/deviation; in-world Blueprint image/vector/volume guides; geographic TODOs/journal/viewpoints/screenshots; Atlas/Timeline/export/`.oceanproject`; visual Expansion Planner and eventual asymmetric `minX/maxX/minZ/maxZ` canvas bounds. Implement incrementally with safe migrations and honest completion labels.

# CURRENT HANDOFF — 2026-08-26

The user reports that the Minecraft/Fabric 26.2 compile bugs uncovered during the v55-v58 test gate have now been fixed in the **local working tree**. Earlier authoritative compile failures included private/protected Mojang API access (`GenerationChunkHolder#getOrCreateFuture`, `ChunkMap#createEmptyChunk`, `ChunkMap#getVisibleChunkIfPresent`), stale `ServerPlayer#serverLevel()` mappings, and then a large client-render/GUI compatibility tranche. Treat the user's current local source as newer than the packaged v55-v58 candidates and likely newer than GitHub code unless those fixes have been committed/pushed.

**First action in a new chat:** inspect the current repository/local branch state before editing. If the user's compile fixes are not in GitHub yet, get them committed/pushed or work from the current uploaded/local source rather than resurrecting old v58 code. Do not reintroduce the previously-fixed access/mapping bugs.

## Validation status
- User reports the compile bugs are fixed.
- Do **not** infer that runtime behavior has been validated unless a successful launch/playtest is explicitly confirmed.
- The next gate is therefore runtime/regression testing on a copied/disposable world, then continuation of implementation.

## Immediate runtime test matrix
1. Launch Minecraft 26.2/Fabric with the current local build and open an existing/copied Ocean Canvas world.
2. Verify project schema 2→3 migration preserves regions, notes, planning vectors, reference metadata and Pregen profile.
3. Planning regression: Straight/Smooth, vertex drag/snapping, reference image rendering/registration, cross-sections, analysis layers.
4. Health: Run Deep Scan; verify Legacy Unverified vs Contradictions; metadata repair must change no blocks.
5. Adaptive Pregen: bounded-region Quiet/Balanced/Overnight/Custom runs; observe TPS/MSPT, heap, queue depth, clean drain, learned benchmark persistence.
6. Rewipe: exact preview → View In World → Return to Ocean Canvas → cancel/timeout/confirm; no stale preview.
7. Restore: disposable terrain only; validate terrain, structures, block entities, lighting, seams, save/reload, then Rewipe the same area.
8. General regression: Settings/Mod Menu route, Region/Project/Rules/Plan/Health tabs, Archive locks, coordinate editing, image assets, job overlays.

# Remaining implementation work after runtime gate

## Priority 1 — Physical Deep Canvas Health
- Add actual terrain/block/biome/structure sampling beyond metadata consistency.
- Targeted scopes: chunk, temporary selection, saved region, whole canvas.
- Health heatmap and per-chunk classifications: healthy, ungenerated, generated-but-unprocessed, unexpected terrain, processing incomplete, pending retry, state mismatch, protected/archived, etc.
- Conservative targeted physical repair with explicit preview; never silently modify protected/archived/player-modified terrain.
- Diagnostic/support codes, self-test, crash/interrupted-job recovery dashboard, recurring-failure trends.

## Priority 2 — Adaptive Pregen v2 / Overnight workflow
- Automatic calibration/benchmark of sustainable throughput on the actual machine/world.
- Rich visible telemetry: MSPT, throughput, outstanding queue, heap/GC/save pressure, confidence-bounded ETA.
- Persisted job queue and workflows such as Rewipe → Pregen → Health Scan.
- **Run Overnight** mode with idle acceleration, safe pause/backoff, morning completion/error report.
- Keep the ~20k×20k overnight target as a performance goal, not a guaranteed rate.

## Priority 3 — Planning/reference polish
- Registration magnifier/thumbnail for precise control-point picking.
- Missing-asset Locate/Replace UX polish and optional reference revision/A-B comparison.
- Dedicated Bezier/smooth handles rather than only Catmull-Rom toggle.
- Brush/lasso/rectangle tools and add/subtract/intersect geometry operations.
- Linked endpoints, planning hierarchy/parent-child UI, variable-width fills, advisory constraints, Focus/Solo mode.
- Optional controlled multi-anchor image warping and clipping masks.

## Priority 4 — Blueprint/terrain design expansion
- Verify/rebuild the in-world renderer against the exact 26.2 rendering pipeline if the compile-fix tranche changed or temporarily disabled any Blueprint drawing path.
- Continuous textured tile projection with LOD rather than only sampled mosaic, once stable.
- Richer vertical guides and 3D blueprint volumes.
- Configurable analysis opacity/band thresholds/contour interval.
- Watershed/drainage advisory analysis.
- Planned-vs-actual elevation and coastline deviation heatmaps.
- Scale simulator, ghost ruler, distance buffers and reference stamps.

## Priority 5 — Project organization/history
- Region folders/groups/hierarchy and inherited rules with provenance/Explain This.
- Geographic TODO polish, completion checklists, dependencies/blockers, region statistics/bookmarks/thumbnails.
- Operation history, named metadata snapshots, automatic restore points, snapshot diffs and world changelog.
- Recovery Mode/read-only fallback and feature/data-format capability registry.
- Full Ocean Canvas project export/import independent of terrain.

## Priority 6 — Long-term visualization/export
- Natural-feature catalog and Implemented-plan promotion.
- Atlas view/styles and optional exploration-hidden labels.
- High-resolution/static planning-map export and optional read-only HTML/standalone map.
- World Timeline using periodic project/map snapshots.
- `.oceanproject` shareable package.

## Priority 7 — Expansion architecture
- Visual Expansion Planner with new/reused chunk counts, protected intersections, learned ETA and disk forecast.
- Migrate from centered square `canvasSize` to backward-compatible asymmetric `minX/maxX/minZ/maxZ` bounds.
- Multiple canvases/dimensions remain later than a rock-solid Overworld workflow.

## Handoff contract
Every build/handoff must update this file with actually implemented vs planned, save/network/config migrations, known risks/limitations, exact build/test status, current build identity and next recommended work. Never rely on chat history alone for an important Ocean Canvas decision.
