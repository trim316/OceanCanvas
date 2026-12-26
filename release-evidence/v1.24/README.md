# OceanCanvas V1.24 deep survey evidence

[Production source](https://github.com/trim316/OceanCanvas/commit/8660743e9eed7e1727dbf5abba03a2b2e6e64846) built with Java 25. All 68 automated tests passed. The [observations](results.json) include selected log lines, SHA-256 hashes of the full local logs and hashes of the installed mod. The [release check](../../scripts/native/v124_checks.py) verifies those mod identities and compares every packaged entry against V1.23.

| Minecraft Java 26.4.1 scenario | Observed result |
| --- | --- |
| Dedicated server on a 500-block save | Cancelled, restarted and read 1,024 records, checking all 185,856 columns of 726 eligible chunks. No issues. |
| Replace sand with stone at 5,40,3 and flush | Detected the single affected chunk at 0,0. That column is outside the four quick samples. The new result command reported unexpected terrain. |
| In-game manager on a separate copy | Selected the deep scope and saw 185,856 columns, 726 checked and 298 skipped. |
| In-game deep area on a separate copy | Applied the first map region selection, clicked through the scope control and scanned 225 chunks with 57,600 columns. The remaining 31 were boundary chunks. |
| Dedicated server on a 4,000-block save | All 62,500 records present. Checked 15,203,584 columns across 59,389 eligible chunks with no issues. Skipped 3,111 terrain comparisons. |

The first UI test failed on the World Health tab assertion during startup. The driver now waits for clickable controls before interacting. Both UI runs passed with the same unmodified production JAR. The selection probe sets a region through the screen selection method. The probes are test-only.

To reproduce on D with prepared Fabric stages and cached assets, pass the installed JAR as JAR below. Each lab must be new. The small test edits only a disposable copy.

    python scripts/native/stored_checks.py D:/oc33release500 D:/labSmall JAR deep
    python scripts/native/stored_checks.py D:/oc33size4000 D:/labLarge JAR deep 4000
    python scripts/native/multidimension/client.py D:/labClient D:/oc33release500 JAR deep
    python scripts/native/multidimension/client.py D:/labArea D:/oc33release500 JAR area

Deep surveys validate expected bedrock, floor, water layers, selected biome height and heightmap values. They stop at the first failure per chunk. They do not audit every vertical block, light propagation or structure interiors. Save before scanning. Survey results expire at restart. The new scope has no measured 20K scan time. The [20K generation and offline save audit](../v1.22/) remain applicable to the unchanged generator.
