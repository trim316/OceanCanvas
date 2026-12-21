# OceanCanvas V1.18 release evidence

Source d3523d75368ca4c75b9c9e260c91cd7de16308a1. Build 26.2-v253.125.72.0. The Gradle production build passed 62 tests, with no errors, skips or failures. Minecraft Java 26.2 ran on Fabric Loader 0.19.3, Fabric API 0.157.0+26.2 and Java 25. All runs used disposable saves. The runtime excerpts list SHA-256 hashes of installed binaries, including earlier development builds.

## Unsafe reads

A short replay of the two V1.17 generation centers did not reproduce the warnings reliably. The separate test mod in scripts/native/edgeprobe instead calls Minecraft's sculk feature during decoration at two chunk centers, one inside and one outside Ruby. It requests a point two chunks away in managed terrain above the surface. The game permits a one-chunk radius. Each V1.17 control produced 14 unsafe reads. The released JAR produced zero. A local control read succeeded in every case. Neither test mixin is packaged in the mod.

The production guard applies while the sculk feature runs in the same world-generation region on the current thread. It intercepts only off-limits block and fluid queries into managed columns. The feature sees a dry solid boundary without fetching a neighbor or placing any block. In-range reads and exterior targets retain Minecraft behavior. The patch does not disable the game's diagnostics.

compare.py independently checks decoded biome and block names plus heightmap and structure tags. In the final pair the six sampled chunks, including two exterior chunks, matched. A second V1.17 control showed 46 foliage and air differences at exterior chunk 5,0 and different heightmaps. An earlier development comparison also had 43 such differences. At this location decoration varies across runs even with an unchanged JAR.

## Maximum-scale regression and recovery

Two new 20,000-square oceans ran on a copied completed Overworld, seed 4182026, overnight profile, vegetation on, 6 GiB heap, 10 active processors, view and simulation distances 2, max-tick-time=240000. The operation took 10,207.618 seconds from submitting the first previews to the last COMPLETE response, including downtime. This excludes the final manual flush, shutdown, checks and copy. There were 393 delay reports up to 36.846 seconds. Windows performance counter telemetry was unavailable at startup.

The host interrupted two sessions. The first saved Studio at 582,867 and Ruby at 574,366. The second reached 615,872 and 607,416. The first JAR differed from the resumed build in four project and transfer classes listed in runtime.txt. The sculk guard did not change. All three sessions logged zero unsafe reads. The guard ran in Studio at the original exterior source chunk -374,626. The regression check decoded 983,040 blocks over both dimensions at the five original in-canvas diagnostic locations. The sixth location lies outside the canvas.

The last restart logged truncated ticket and raid data after the second interruption. This lab had no saved tickets or active raids. Minecraft regenerated readable metadata, including a reset tick counter. The event is not evidence of lossless recovery. The release adds atomic replacement for ticket, raid and planning files. It does not recover previously truncated files. A separate Minecraft test injected partial writes of both vanilla tags. The harness verified that the old files were byte-identical and readable and checked temporary-file cleanup. This simulates an interrupted write, not every possible hardware failure.

The final JAR reopened a copy of the finished world, verified both COMPLETE records and water at the center and two opposite corners in each ocean. Fresh Overworld speeds and the uninterrupted V1.17 two-job measurement retain their original build identities. No fresh full-size timing is attributed to the final atomic-save build.

## Project portability

The final client created two independent roads sharing an ID and a Ruby reference layer. It exported both planning sheets and the image into one .oceanproject package. A separate world imported the file and the harness checked the saved NBT in both dimensions. Ruby alone received the reference image. The visual expansion preview used Ruby's 64-position starting area. After restart Ruby covered 144 positions including 80 retained positions, Cove stayed at 400, and no Overworld expansion was queued. This fixture checks retention. Earlier generation tests cover expansion onto new terrain.

## Reproduction

Use the test scripts only with disposable, isolated worlds. The edge and fault modes in scripts/native/multidimension/run.py compile separate test-only mixins. The bundle and merge modes in client.py exercise the in-game transfer. The growth mode in run.py checks a restart. Run scripts/native/check_native_save.py with --studio and --ruby separately after stopping the server. Use scripts/native/multidimension/diagnostics.py LAB --regression for the original diagnostic coordinates. The save audit checks chunk signatures, heightmap array presence and sizes, lighting, ocean cells, coordinates and sampled decoded NBT. It does not individually inspect every container or every height value. Run python scripts/native/boundary_checks.py from the repository root to compare the candidate against the included evidence.
