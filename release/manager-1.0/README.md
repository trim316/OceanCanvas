# OceanCanvas World Manager 1.0

A Java 25 desktop companion for completed OceanCanvas 26.2 native worlds. It uses the same offline archive and region code as the server. Keep this application outside the mods folder.

## Start

1. Install the [server mod and Fabric API](https://github.com/trim316/OceanCanvas/blob/a97b4ff/release/v1.0/README.md) and generate a fresh world. Wait for **OC finished COMPLETE**, then type **stop** and wait for server exit.
2. Download OceanCanvas-Manager.jar from this release. Run `java -jar OceanCanvas-Manager.jar` or append a quoted path to the world folder.
3. Select **Open world** and choose the directory containing level.dat. Verify the seed and width. The field along the bottom contains the JVM options for this save. Keep the original seed and generate-structures setting.
4. Click a region. Ctrl-click or Command-click to select several. North is up. Each square represents 512 × 512 blocks. The white outline shows your selection.

## Protect work

Back up the stopped world first. Protect selection and Remove protection write the protected.regions file in the selected save. Reopen the world after editing it elsewhere. Orange marks protected regions, gray marks partial regions, green marks restored regions and blue marks canvas. Protection takes precedence over other colors.

Protection limits OceanCanvas repair and region replacement. Players, vanilla mechanics and external tools can still change terrain. Old backups retain their old locks. Create a new backup after changing protection.

## Restore or rewipe

Select one full unlocked region and choose an unused world name outside the source. The manager creates a full sibling ZIP ending in -before.zip and checks for structure crossings. Allow space for the ZIP and an additional uncompressed world. Cancelling after preview retains the ZIP. The second confirmation prepares a new copy.

**The selected region in the copy loses all edits, inventories, entities and points of interest.** Keep the source and ZIP. The manager refuses known crossings and missing neighboring data. New structures can still cross seams, terrain can flood, and plant placement may change. Only open the copy using the matching OceanCanvas server with level-name set to the copy. Wait for completion. Keep unfinished .partial outputs out of use.

## Checks and limits

The packaged application passed protection, stale selection, session lock, receipt, pending job and map control tests. On a disposable 4,000-block world it refused a locked target, rechecked lock changes and staged a vanilla copy. The server integration run restored 1,024 chunks in 25.809 seconds with eight biomes. This time excludes backup and file copying. The [server measurements](https://github.com/trim316/OceanCanvas/tree/a97b4ff/release-evidence/native-54.3) apply to the unchanged server JAR.

This release covers offline world management. It does not provide live synchronization, arbitrary block masks, project import, or in-game controls. The main mod's full project certification remains open.
