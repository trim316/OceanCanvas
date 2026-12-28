# Ocean Canvas

## V1.28 for Minecraft Java 26.4.1

V1.28 adds 16 × 16 chunk protection for historical imports and restart checkpoints for scheduled deep surveys. On this build, ordered generation took 292.603 seconds for 4,000 × 4,000 and 5,089.992 seconds for 20,000 × 20,000. The 20K scan checked 389,464,064 columns with no missing records or flagged issues.

Older versions ignore imported chunk locks. Keep a complete pre-upgrade backup. Importing locks does not restore owners, permissions, biome overrides or historical jobs. Missing media still needs an original file. Exterior decoration can vary with vanilla scheduling.

[Download the installation bundle](https://github.com/trim316/OceanCanvas/releases/download/v1.28/OceanCanvas-V1.28-install.zip) | [Guide](release/v1.28/README.md) | [Measurements](release-evidence/v1.28/README.md)

Use Java 25, Fabric Loader 0.20.1 and Fabric API 0.170.0+26.4.1. Install [the JAR](https://github.com/trim316/OceanCanvas/releases/download/v1.28/oceancanvas-26.4.1-v253.125.82.0.jar) in mods. For a new world set `-Doceancanvas.newSize=4000 -Doceancanvas.profile=overnight -Doceancanvas.vegetation=true`. Add `-Dmax.bg.threads=1` for Ordered mode. Open **M** or **/ocmap** and check **/oceancanvas manager forecast**. Back up existing saves before upgrading.

Use **M → Generation → Overnight check → Queue once** for automatic saving, a full stored survey and a persistent report after generation. Keep the server ticking.

To import saved protections on a backup, use **M → Inspector / Go to → Selection tools → Legacy locks**. Review all purple cells before confirming. Each purple cell contains proposed chunk locks in the default mode.

Use **Projects → Atlas → Find saved** to preview discoveries in unloaded chunks. World Health checks every eligible column in deep mode. Use deep area for map selections and `/oceancanvas manager health result 0 0` to inspect chunk 0,0. See the [release tests](release-evidence/v1.28/) and the [roadmap and limits](docs/roadmap.md).

### Earlier release notes


## OceanCanvas V1.21 for Minecraft Java 26.4.1

[Download JAR](https://github.com/trim316/OceanCanvas/releases/download/v1.21/oceancanvas-26.4.1-v253.125.75.0.jar) | [Install and commands](release/v1.21/README.md) | [Test evidence](release-evidence/v1.21/README.md)

Use Java 25, Fabric Loader 0.20.1 and Fabric API 0.170.0+26.4.1. Back up the stopped world and test upgrades on a copy. A new native server needs a size setting such as `-Doceancanvas.newSize=4000`. Press **M** or use **/ocmap**.

This version adds portable Timeline history and journal screenshots, imports classic workspace records and updates native generation and rendering for 26.4.1. The 4,000 and 20,000 block runs finished in 2 min 54 s and 1 h 11 min 44 s. Both passed disk audits. [Follow-up certification](release-evidence/v1.21/recertification/README.md) covers concurrent maximum dimensions, guardians, controlled exterior comparisons, VM recovery and the completed historical restoration campaign.

## Earlier releases and project history

> Ocean Canvas exists so players can spend years building the world they imagine—not years fighting world generation.

Ocean Canvas is a Fabric mod for Minecraft 26.2 that creates a configurable, expandable ocean build region while preserving vanilla world data, retaining restore provenance, and avoiding save lock-in.

## V1.20 for Minecraft Java 26.2

[Installable JAR](https://github.com/trim316/OceanCanvas/releases/download/v1.20/oceancanvas-26.2-v253.125.74.0.jar) | [Studio ZIP](https://github.com/trim316/OceanCanvas/releases/download/v1.20/OceanCanvas-Studio-26.2.zip) | [Commands](https://github.com/trim316/OceanCanvas/blob/v1.20/release/v1.20/README.md) | [Evidence](https://github.com/trim316/OceanCanvas/tree/v1.20/release-evidence/v1.20)

Build v253.125.74.0 from b31ab657363030474a33bb738e42bf7e7662bc84. Back up the stopped world, data packs and local references. Replace the old JAR in the client and server mods folders. Use Java 25, Fabric Loader 0.19.3 and Fabric API 0.157.0+26.2. Open **M** or **/ocmap**.

In the dimension you want to expand, choose **Projects > Grow / files**. Enter west, north, east and south additions in blocks. Select **Preview**. Check the new, retained and locked counts, free space and time estimate before choosing **Queue** and confirming. Restart with the same settings. Keep a separate backup.

The exact JAR completed fresh 500, 5,000 and 20,000 block Overworld runs in 21.210, 323.919 and 4,356.812 seconds through the completion receipt. The 20,000 run passed the full 1,562,500-chunk disk audit. Generation can delay server ticks. Avoid competing disk transfers during generation.

## V1.19 for Minecraft Java 26.2

[Installable JAR](https://github.com/trim316/OceanCanvas/releases/download/v1.19/oceancanvas-26.2-v253.125.73.0.jar) | [Studio ZIP](https://github.com/trim316/OceanCanvas/releases/download/v1.19/OceanCanvas-Studio-26.2.zip) | [Commands](https://github.com/trim316/OceanCanvas/blob/v1.19/release/v1.19/README.md) | [Evidence](https://github.com/trim316/OceanCanvas/tree/v1.19/release-evidence/v1.19)

Source 5b630c959c2c88e8c256286ebdc0ec325d2bbc78. Back up the stopped world, data packs and local references. Replace the old OceanCanvas JAR in the client and server mods folders. Use Java 25, Fabric Loader 0.19.3 and Fabric API 0.157.0+26.2. Press **M** or use **/ocmap**.

The release JAR generated two new 20,000 x 20,000 canvases concurrently in 9,944.066 seconds on a completed Overworld. Both saves passed the full chunk audit and reopened in Minecraft. Large jobs caused tick delays. Schedule them without players online.

Use **records archive** for searchable historical SavedData across two folder layouts, including unfamiliar schemas. Existing typed importers handle recognized records. Drop a backup folder into Planning to repair linked image originals and rebuild missing tiles from matching files, ZIPs or .oceanproject packages. Unknown jobs and policies remain inactive. Images need a surviving byte-identical copy.

## V1.18 for Minecraft Java 26.2

[Installable JAR](https://github.com/trim316/OceanCanvas/releases/download/v1.18/oceancanvas-26.2-v253.125.72.0.jar) | [Studio ZIP](https://github.com/trim316/OceanCanvas/releases/download/v1.18/OceanCanvas-Studio-26.2.zip) | [Commands](release/v1.18/README.md) | [Evidence](release-evidence/v1.18)

Source d3523d75368ca4c75b9c9e260c91cd7de16308a1. Install Java 25, Fabric Loader 0.19.3 and Fabric API 0.157.0+26.2 on client and server. Back up the stopped world and all data packs first.

V1.18 bounds sculk probes, adds a multi-sheet .oceanproject format, scopes visual expansion to the active dimension and protects raid, ticket and plan files against interrupted replacement. Version 1 packages remain readable. The server and client should match. The native terrain format is unchanged.

62 tests passed. Controlled V1.17 runs each reproduced 14 unsafe terrain reads. V1.18 produced zero. The two-canvas run included two restarts and completed in 10,207.618 seconds on development builds with the same guard. See the evidence for the exact build sequence and saved-data incident.

## V1.17 for Minecraft Java 26.2

[Installable JAR](https://github.com/trim316/OceanCanvas/releases/download/v1.17/oceancanvas-26.2-v253.125.71.0.jar) | [Studio ZIP](https://github.com/trim316/OceanCanvas/releases/download/v1.17/OceanCanvas-Studio-26.2.zip) | [Commands](release/v1.17/README.md) | [Evidence](release-evidence/v1.17)

Source c768cfb388314f35142c19f0421616edde315b4c. Install Java 25, Fabric Loader 0.19.3 and Fabric API 0.157.0+26.2 on client and server. Back up the stopped world and all data packs first.

| Scope | V1.17 result | Boundary |
|---|---|---|
| Planning | Independent sheets, references, Blueprint, Atlas promotion and scoped package imports. A live client switched Ruby → Cove → Ruby. | The project book stays shared. One planning sheet per package. |
| Migration | Schema 1 plan migration, packed Atlas stops, phase and milestone rows, editable blockers, and recovery from an archived V1.16 import. | Supported source schemas and intact archives only. |
| Generation | Studio and Ruby generated concurrently on the published binary in 9,413.318 s combined. Both saves passed full chunk audits and restart checks. | Two new 20,000-square canvases on a completed Overworld. Vanilla sculk read diagnostics are documented in the evidence. |

59 production tests passed. Secondary jobs share admission and checkpoint budgets. The structure template cache supports concurrent lookups. Planning sheets now carry an optional dimension key, absent for older Overworld sheets. Install matching versions on both sides and preserve all dimension data. Earlier sections below describe prior versions.

## V1.16 for Minecraft Java 26.2

[Installable JAR](https://github.com/trim316/OceanCanvas/releases/download/v1.16/oceancanvas-26.2-v253.125.70.0.jar) | [Studio ZIP](https://github.com/trim316/OceanCanvas/releases/download/v1.16/OceanCanvas-Studio-26.2.zip) | [Commands](release/v1.16/README.md) | [Evidence](release-evidence/v1.16)

Source cdf531c5ac5c9907d600b70aeba3681482fb0ee5. Install Java 25, Fabric Loader 0.19.3 and Fabric API 0.157.0+26.2 on client and server. Back up the stopped world and all data packs first.

The shared project book now tracks dimension identity across Atlas, Timeline and portable records. Existing entries default to the Overworld. Keep the complete backup and use matching V1.16 clients. Storage adds optional dimension keys to entries and frames, plus local visit folders per ocean. No terrain format or generation changes.

57 automated tests passed. Minecraft fixtures cover identical coordinates in Ruby and Cove, duplicate suppression, a headless region checkpoint, and an in-game Ruby Atlas export. Earlier generation and storage evidence retains its original build identity. Limits include the shared 32-frame history, loaded-only surveys, Overworld planning layers and recognized historical schemas. Separate dimension planning layers and simultaneous maximum workloads have no certification.

## V1.15 for Minecraft Java 26.2

[Installable JAR](https://github.com/trim316/OceanCanvas/releases/download/v1.15/oceancanvas-26.2-v253.125.69.0.jar) | [Studio ZIP](https://github.com/trim316/OceanCanvas/releases/download/v1.15/OceanCanvas-Studio-26.2.zip) | [Commands](release/v1.15/README.md) | [Evidence](release-evidence/v1.15)

Source c561d1d59f4c48da1e57aeddf0ef24c15a3ca580. Install Java 25, Fabric Loader 0.19.3 and Fabric API 0.157.0+26.2 on client and server. Back up the stopped world and all data packs first.

| Scope | Verified | Limits |
|---|---|---|
| Studio | 20,000 square in 4,450 s, saved chunk audit and final JAR restart | Timed on an earlier V1.15 build with the same scheduler. Peak delay 72.45 s with a 120 s watchdog. |
| Named canvases | Two independently generated dimensions, retained expansion, region locks, in-game selection and isolated recovery | OceanCanvas data packs only. No simultaneous maximum-scale certification. |
| Policies | Inherited protection and quiet flags, restart, blocked unlock and explicit release | Quiet applies to future managed structures. |
| Migration | Historical task links, checklist updates, V1.14 reimport and local image lookup | Only supported schemas and available source files. |

## V1.14 for Minecraft Java 26.2

[Installable JAR](https://github.com/trim316/OceanCanvas/releases/download/v1.14/oceancanvas-26.2-v253.125.68.0.jar) | [Studio ZIP](https://github.com/trim316/OceanCanvas/releases/download/v1.14/OceanCanvas-Studio-26.2.zip) | [Commands](release/v1.14/README.md) | [Evidence](release-evidence/v1.14)

Source 2772fff67950099e38633ffdcdf1882559274d94. Java 25, Fabric Loader 0.19.3, Fabric API 0.157.0+26.2. Use matching versions on both sides. The Studio pack is unchanged from V1.13. Back up the stopped world including datapacks. Earlier sections document historical releases.

| Scope | Implemented and tested | Limits |
|---|---|---|
| Studio generation and expansion | Dedicated bounds, lock file, adaptive ticket queue, pause, restart, resume and expansion. 500 square to 890 square in the fixture. Disk audit covered 1,834 eligible chunks. | Two supported ocean dimensions. Studio shares the server, seed, initial size and structure configuration. No independent Nether, End or arbitrary registry support. |
| Studio protection and recovery | In-game lock preview and confirmation, protected transfer refusal, three-file rollback, retry and entity restore with duplicate refusal. Overworld control block survived. | Locks are management exclusions. They do not disable vanilla loading, player edits or adjacent generation. Same-world trusted ZIP and loaded complete groups required. Players share inventories between dimensions. |
| Atlas | Registered a loaded biome and verified deduplication. Includes structure starts, sampled landforms and built plan bookmarks. | Landform and built-plan branches need dedicated fixture coverage. No exhaustive offline catalog or mod-specific feature interpretation. |
| Existing roadmap | V1.0 benchmarks and V1.12 storage fault evidence retained with their original identities. V1.13 planning and migration evidence retained. | No 20k Studio certification. Advanced external asset reconstruction, arbitrary legacy schema conversion, more general inherited policies and unified cross-dimension project history remain open. |

Studio stores state-v1 and protected.regions in oceancanvas-native/studio. Preserve those with the dimension and restore them together from a consistent backup. New Studio actions use the manager command channel. Avoid downgrading after expansion.

## V1.13 for Minecraft Java 26.2

[Installable JAR](https://github.com/trim316/OceanCanvas/releases/download/v1.13/oceancanvas-26.2-v253.125.67.0.jar) | [Optional Studio data pack](https://github.com/trim316/OceanCanvas/releases/download/v1.13/OceanCanvas-Studio-26.2.zip) | [Commands](release/v1.13/README.md) | [Evidence](release-evidence/v1.13)

Source 7d56e0d1b91bcae33ef586115a58752e20aba92a. Install matching builds on both sides. Java 25, Fabric Loader 0.19.3 and API 0.157.0+26.2. Back up the stopped world before upgrading. Earlier headings record historical scope.

| Original area | Delivered and checked | Boundary |
|---|---|---|
| Task relationships | Direct workspace import, upgrade of a V1.12 import, repeat-safe link restoration, completion and cycle checks. Project packages remap all prerequisite IDs. | Compatible workspace schemas only. New project JSON adds extraNeeds. No downgrade after editing. Package remapping for multiple prerequisites has no dedicated multiplayer round trip. |
| Complex planning | Client/server subtraction preserved a courtyard as four editable parts. Unit tests checked islands, nested islands and multiple holes. | Integer vertices and simple input contours. The result is a group of parts. No general curved mesh or single editable hole primitive. |
| Watershed and drainage advisory | Client ran the spill solver and switched layers. Random grids checked runoff conservation. | Loaded samples only. Open boundaries, no dynamic water or erosion model. |
| Additional canvases | Optional Studio dimension generated and persisted independently of the Overworld. A sampled exterior matched section states, biomes, light and heightmaps. | Studio uses the initial square on demand. Manager operations, expansion, recovery and pregen remain Overworld-only. Arbitrary dimension sets and independent per-dimension policies remain open. |
| Prior generation and recovery | Prior V1.0 scale measurements and V1.12 fault tests retained with their original build identities. | No V1.13 scale recertification. Arbitrary historical schemas, external asset restoration, complete feature catalog and broader policy inheritance remain open. |

## V1.12 for Minecraft Java 26.2

[Download the JAR](https://github.com/trim316/OceanCanvas/releases/download/v1.12/oceancanvas-26.2-v253.125.66.0.jar) | [Install and use](release/v1.12/README.md) | [Test evidence](release-evidence/v1.12)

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

[Download the JAR](https://github.com/trim316/OceanCanvas/releases/download/v1.11/oceancanvas-26.2-v253.125.65.0.jar) | [Installation and commands](release/v1.11/README.md) | [Minecraft tests](release-evidence/v1.11)

Source cfff18158babd4c58c75259c6c2c7923785836bd. Install on client and server. Back up the stopped world first. Earlier releases below describe their original scope.

| Capability | Verified | Limits |
|---|---|---|
| Live terrain and structure recovery | Fixed 16-chunk cap removed. Verified 25 chunks with independent comparison. | Loaded chunks, heap, server tick time and complete groups constrain batch size. |
| Mobile entities | Restored original UUID, refused duplicate and verified saved pig. | No global relationship or cross-world reconciliation. |
| Player recovery | Online inventory, equipment and Ender chest saved. | Requires the same online UUID and closed menus. |
| Interruption recovery | Forced JVM exit before commit for terrain, entities and player inventory. All rolled back on restart. | File-level scope. No power-loss certification. |
| Historical records | Converted a fixture with all 16 store types into searchable JSON lines and imported a historical lock. | Some fixture stores contained only schema fields. Legacy-only fields remain read-only. |

## V1.10 for Minecraft Java 26.2

[Download the JAR](https://github.com/trim316/OceanCanvas/releases/download/v1.10/oceancanvas-26.2-v253.125.64.0.jar) | [Installation and commands](release/v1.10/README.md) | [Minecraft verification](release-evidence/v1.10)

Source 463d446891142f2149a838929c99f169e4dc60f4. Back up the stopped world. Install on client and server. The sections below describe earlier releases.

| Feature | Verified in V1.10 | Limits |
|---|---|---|
| Live recovery | Restored shipwreck pieces, references, inventory and both tick queues across restart. Rejected split structure, split chest and stale token. | Trusted same-world backup and complete groups of up to 16 loaded chunks. Excludes mobile entities and player inventories. No crash-atomic rollback. |
| Legacy workspace | Imported six records across three historical stores with original-file archive and link checks. | First dependency retained. Auxiliary evidence and pipeline stores preserved as archives. External assets stay separate. |
| Planning | Applied scale, self-crossing detection, subtraction and intersection passed in Minecraft. Earlier union, lens and Blueprint checks retained. | One simple contour with block rounding. |

## V1.9 for Minecraft Java 26.2

[Download the JAR](https://github.com/trim316/OceanCanvas/releases/download/v1.9/oceancanvas-26.2-v253.125.63.0.jar) | [Installation and commands](release/v1.9/README.md) | [Minecraft verification](release-evidence/v1.9)

Source 606ed8100dcb8f18bc0e90efadb5e27c630cbd10. Back up before installing the same version on server and client. Earlier milestones reflect their respective builds.

| Scope | V1.9 verification | Limits |
|---|---|---|
| Live terrain transfer | Four full chunks in both directions, including biome cells and all four saved heightmaps. Adjacent control unchanged. | 16 loaded chunks per command. Matching source backup required. No live structure, inventory or tick transfer. |
| Legacy migration | Project, milestone, terrain state and lock fixture passed restart. V1.8 planning migration retained. | Supported native SavedData only. Whole-region protection for legacy modified and vanilla terrain. |
| Planning | Polygon union and registration magnifier passed Minecraft interaction checks. Saved structure bookmark and deduplication verified. | Single contours. Apply scale and crossing checks compiled. Catalog reads loaded structure starts only. |

## V1.8 for Minecraft Java 26.2

[Download the JAR](https://github.com/trim316/OceanCanvas/releases/download/v1.8/oceancanvas-26.2-v253.125.62.0.jar) | [Install and commands](release/v1.8/README.md) | [Minecraft tests](release-evidence/v1.8)

Source bb6401ff25f8fa7ae7cc4ba065b1ffbdb13759fc. Install on client and server. Back up the stopped world before upgrading. Earlier milestones below describe their own release.

| Capability | Verified scope | Remaining limits |
|---|---|---|
| Scheduling | Persistent one-shot and recurring saves and loaded health scans, cancellation and restart | No unattended destructive operations or arbitrary command chains |
| Live terrain | Confirmed single-chunk canvas block replacement with a 4,096-block cap and change log | Full seed regeneration and biome replacement still require a stopped copy |
| Structure distribution | All five types observed across V1.7 and additional fixtures. Four new grid runs passed piece-reference checks | Sampled seeds and bounds only |
| Historical data | Schema 1 planning fixture upgraded with ID conversion, backup and restart | Other historical stores and external links remain outside migration |
| Planning | In-game scale outlines, distance and time estimates, cursor square and draft stamp | Registration lens compiled. Dedicated lens and polygon interaction tests remain open |

## V1.7 for Minecraft Java 26.2

[Download the JAR](https://github.com/trim316/OceanCanvas/releases/download/v1.7/oceancanvas-26.2-v253.125.61.0.jar) | [Install and upgrade](release/v1.7/README.md) | [Minecraft tests](release-evidence/v1.7)

Source a837d06adcc8a5f045e1425788288607394974cf. Install the same version on client and server. Back up the stopped server before upgrading. Keep all native metadata and avoid downgrading.

| Scope | Latest evidence | Limits |
|---|---|---|
| Structure rules | Five ocean types with per-zone chance, spacing, separation, salt, exclusion and priority. Cold ruin observed in the permitted zone. | Warm ruins and ocean portals need dedicated validation. No arbitrary registry list. |
| Recovery and automation | Confirmed copy with disjoint rectangles, expansion mask checks and automatic pregen, verification, save and report. Vanilla and rewipe passed independent disk checks. | Complete chunks with readable surrounding data only. No live replacement, general scheduling or crash certification for new workflows. |
| Blueprint | In-game island with ten solid faces. Closed-area polygon operations compiled. | Simple contours. Boolean editing awaits interaction testing. |
| Scale and earlier features | Retain the previous measurements and limitations below where unaffected. | No scale claim for custom grids. Historical database migration, exhaustive feature catalog, full hydrology and multiple dimensions remain open. |

### Historical V1.6 evidence

## V1.6 for Minecraft Java 26.2

[Download the JAR](https://github.com/trim316/OceanCanvas/releases/download/v1.6/oceancanvas-26.2-v253.125.60.0.jar) | [Install and upgrade](release/v1.6/README.md) | [Maximum expansion audit](release-evidence/v1.6) | [Feature status](docs/roadmap.md)

Update both ends and keep the original server settings. Open **M** for scoped health scans, planning, project transfer and expansion. The second expansion reached a 20,000-block square after a forced interruption. Previously saved terrain remains in place.

## V1.5 for Minecraft Java 26.2

[Download V1.5](https://github.com/trim316/OceanCanvas/releases/tag/v1.5) | [Installation and controls](release/v1.5/README.md) | [Minecraft validation](release-evidence/v1.5)

Build 26.2-v253.125.59.0 adds **M → Projects → Grow / files**. Update both ends for the new project protocol. Back up before expanding. Preserve the original startup width and all expansion receipts. Existing chunks can leave vanilla strips. Portable JSON carries project records and eligible planning metadata. Image files travel separately.

All 42 tests passed. In Minecraft the 320-chunk addition took 12.228 seconds. Cross-world transfer and the saved boundary audit passed. Next work includes repeated expansion, forced-interruption tests and larger project packages.

## V1.4 for Minecraft Java 26.2

[Download V1.4](https://github.com/trim316/OceanCanvas/releases/tag/v1.4) | [Installation and controls](release/v1.4/README.md) | [Minecraft validation](release-evidence/v1.4)

Open **M → Projects** for shared checklists, dependencies, journal entries, geographic bookmarks, Atlas exports and the last 32 Timeline frames.

## V1.3 for Minecraft Java 26.2

[Download V1.3](https://github.com/trim316/OceanCanvas/releases/tag/v1.3) | [Installation and controls](release/v1.3/README.md) | [Minecraft validation](release-evidence/v1.3)

Update both client and server. Press **M** and choose **Planning** to draw shared routes, register local images, study loaded terrain and display Blueprint guides.

## V1.2 for Java 26.2

[Download V1.2](https://github.com/trim316/OceanCanvas/releases/tag/v1.2) · [Upgrade and controls](release/v1.2/README.md) · [Minecraft tests](release-evidence/v1.2)

Press **M → World Health** to scan nearby loaded chunks, export a report or preview a repair.

## V1.1 for Java 26.2

[Download the Control Center release](https://github.com/trim316/OceanCanvas/releases/tag/v1.1) · [Installation and commands](release/v1.1/README.md) · [Minecraft validation](release-evidence/v1.1)

Press **M** or run **/ocmap** on a matching server. Select regions, create named zones, inspect boundaries and apply protection in batches.

## V1.0 for Java 26.2

[Download](https://github.com/trim316/OceanCanvas/releases/tag/v1.0) · [Setup, commands and limitations](release/v1.0/README.md) · [Release evidence](release-evidence/native-54.5/certification)

## Historical development state

The earlier GitHub release candidate was `26.2-core-v0.2.28`. The repository now contains the authoritative runtime source plus a GitHub Actions validation pipeline that:

- builds an immutable Java 25 / Fabric 26.2 candidate;
- validates control-plane safety before touching the Minecraft runtime;
- installs the exact candidate transactionally on the self-hosted Windows test machine;
- progresses the permanent runtime ladder `G2 -> G4 -> G9 -> G16 -> PROVEN`;
- preserves durable gate and per-chunk progress across bounded validation slices;
- captures checksum-manifested checkpoint evidence after every slice.

The release candidate preserves the v0.2.27 command-driven full-Canvas flatten/restore path and adds the completed recovery-hardening line through R1-87. One active chunk at a time remains the authority boundary; prior two-, four-, nine-, and sixteen-chunk scale evidence is retained where the exercised implementation is unchanged.

See `docs/runtime-actions.md` for the current GitHub runtime architecture and recovery behavior.

## Safety

Development builds are not release-ready for a permanent world unless a build is explicitly promoted after the full runtime evidence ladder. Ocean Canvas development continues to prioritize reversible behavior, truthful progress reporting, restore safety, and preservation of player-authored world data.
