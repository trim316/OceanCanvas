# Minecraft 26.2 verification

Tested source a837d06adcc8a5f045e1425788288607394974cf with Java 25, Fabric Loader 0.19.3 and API 0.157.0+26.2 on Windows. The production JAR generated 1,024 intersecting chunks for a 500-block canvas in 19.997 seconds with a 2 GB heap, seed 4182026, overnight mode, vegetation and the test rules. The six-chunk mixed operation took 2.860 seconds. Rewiping the four restored chunks took 1.351 seconds. These scheduler times exclude staging and server startup.

The independent nbtlib audit checked full status, lighting flags and heightmap presence on 256 interior chunks. It found a cold ruin at (-6, 0) and no forbidden interior starts. This fixture produced no eligible ship start. Warm ruins, portals, large custom grids and interrupted chunk recovery lack direct certification. The audit also checked section palettes across three saves. The client saved an island range and extracted ten faces on the production renderer. The polygon operation controls compiled but have no separate Minecraft interaction test.

See runtime.txt, audit.txt and solid.png. Run scripts/native/workflow/chain.py from the checkout with an unused lab path, the 500-block Loom fixture directory and the JAR. Run audit.py with the lab path. The client run.py uses a separate unused lab path, the same fixture with an empty planning sheet and the JAR. These probes require the cached Minecraft assets and an accepted EULA.

The prior default creation times were 222.127 seconds at 4,000 and 4,148.236 seconds at 20,000. V1.6 reached the maximum by interrupted expansion in 4,281.264 seconds after restart. These are historical measurements. No new benchmark of custom grids at maximum size was performed.
