# Minecraft Java 26.2 release validation

The installed JAR in all four labs matches the release manifest. Run python scripts/native/archive_checks.py at the repository root to verify these extracts. The optional lab prefix argument refreshes the extracts from local test outputs.

* scale.txt and time.txt cover both secondary dimensions from IDLE through COMPLETE. The 6 GiB dedicated server used the overnight profile with vegetation, ten active processors and a previously completed Overworld. Elapsed wall time includes startup of the two jobs and excludes the final manual flush, offline scans and restart. Minecraft reported tick delays. The time is specific to this host.
* studio.txt and ruby.txt come from check_native_save.py after shutdown. The scans cover chunk metadata, ocean biome cells, lighting flags and heightmaps. Sky checks exclude obstructed columns. reopen.txt covers the saved cursors and water at center and opposite corners in both dimensions on a copy.
* server.txt comes from multidimension/run.py archive. The same unknown filename in two historical paths contains distinct schema 999 fixtures. The test asserts byte preservation and retrieval of both names.
* client.txt comes from multidimension/client.py repair. MapTest.java corrupts a disposable cached source, recovers it byte for byte from a renamed archive entry, checks path isolation, removes a tile and checks repair and idempotency.
* See V1.18 and earlier evidence for unchanged generation, interruption, fault, planning, import and boundary tests. The historical 4,000 run took 222.127 seconds and the single 20,000 run took 4,148.236 seconds.
