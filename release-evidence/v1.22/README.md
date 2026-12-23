# V1.22 test methods

The 500 and 20,000 observations use V1.22. The ordered 4,000 run used V1.21 with the same generation code. Run `python scripts/native/v122_checks.py` from this checkout. It compares every archive entry after normalizing the literal runtime version. Only WorldHealth, GenerationForecast and ManagerNetwork may differ. The engine, recovery routines, client GUI, projection renderer and all resources must match. See the earlier [power and dual-dimension tests](../v1.21/recertification/README.md).

## Exterior controls

Minecraft Java 26.4.1 with Fabric Loader 0.20.1, Fabric API 0.170.0+26.4.1, seed 4182026, ten active processors and identical chunk requests. Vanilla here means Fabric with the same observer and no OceanCanvas. The test probe loads the specified exterior chunks at server startup and never edits them. Compare the full eight-chunk group against each control separately.

* control.txt compares two vanilla saves with parallel generation. Six chunks differed in blocks and two in heightmaps.
* parallel.txt compares V1.21 and vanilla under parallel generation. Four chunks differed in blocks and two in heightmaps. These results do not isolate a mod effect.
* ordered.txt compares the same 4,000-block layout with one background worker. All eight matched.
* partial.txt compares the V1.22 500-block layout with three independent vanilla controls. Two matched throughout. The remaining control differed by 17 leaf-litter cells at chunk 16,16. Biome cells and structure records matched in all trials.

The 500 layout has a boundary through a chunk. The exterior probes compare the first fully exterior chunks. The separate save audit checks the canvas portion of the boundary chunks. No identity claim is made for arbitrary seeds, request orders, mixed chunks or unrelated mod packs.

## Reproduce

Use Windows, Java 25, Python with NumPy and nbtlib, and the cached runtime Gradle dependencies. Start a fresh lab with `python scripts/native/stage.py LAB 500 JAR BASE --native --ordered --forecast`. BASE contains the accepted server eula.txt and matching Fabric API in mods. Use only new directories. Verify the stopped save with `python scripts/native/verify_stage.py LAB JAR 500 LAB/results`.

Use `python scripts/native/exterior.py LAB NEW_PAIR` for ordered comparison. Add `--parallel` for an exploratory parallel run. Add `--control` to start two independent control saves. Use `--compare --replicates PATH_A PATH_B` to include additional saved vanilla observations without regenerating the original pair. Full cells, biome palettes, heightmaps and structure records are compared. Parallel mode reports observed differences and checks for mismatched biomes or structures. Ordered mode requires a complete matching run. Test-only JARs must stay in the lab.
