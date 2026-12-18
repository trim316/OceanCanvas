# Ocean Canvas

> Ocean Canvas exists so players can spend years building the world they imagine—not years fighting world generation.

Ocean Canvas is a Fabric mod for Minecraft 26.2 that creates a configurable, expandable ocean build region while preserving vanilla world data, retaining restore provenance, and avoiding save lock-in.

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
