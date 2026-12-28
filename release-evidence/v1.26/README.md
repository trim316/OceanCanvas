# V1.26 historical protection import

[Source](https://github.com/trim316/OceanCanvas/commit/65dd8c702b33a5648559e9a454bd22542169699b) built with Java 25 and passed all 72 automated tests. The [log extracts and hashes](results.json) identify the production JAR in each Minecraft run. The [release check](../../scripts/native/v126_checks.py) verifies the installed JAR hashes and compares the release with V1.25.

## Minecraft 26.4.1 and Fabric Loader 0.20.1

The dedicated server opened a fresh copy of the completed 500-block stage. A classic file held a packed negative chunk, a compressed run and an inactive zone. A current file held two structure boxes, one outside the canvas. The preview listed exactly three new regions. Changing the input invalidated the confirmation. Malformed data was also rejected. Neither action wrote a lock file. After restoring the fixtures the valid token added three locks. Repeating the preview before and after restart offered zero additions. Source hashes matched after both shutdowns.

A separate client test used a structure crossing X=0 at negative Z. It opened the manager, clicked through the inspector and selection tools, previewed both proposed cells and checked that neither was locked before confirmation. The manager then showed two locked and two edge cells. The saved lock file contained the two expected coordinate pairs.

Run on a prepared stage with an empty destination path, cached Fabric dependencies and Python with nbtlib.

    python scripts/native/safeguards_checks.py D:/oc33release500 D:/newProtectionLab JAR
    python scripts/native/multidimension/client.py D:/newMapLab D:/oc33release500 JAR guards

The [prior 20K survey](../v1.25/) and [generation evidence](../v1.22/) apply to unchanged code. The import was tested on fixtures. It cannot determine which protections an operator intended to retire, and its region granularity can protect land beyond historical boundaries. Use a backup and review the entire preview.
