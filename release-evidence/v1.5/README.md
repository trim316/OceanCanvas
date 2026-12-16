# V1.5 validation

Source f8b1969f070616fff8cb4e980d58e5cfa90d6039. Java 25, Minecraft Java 26.2, Fabric Loader 0.19.3 and Fabric API 0.157.0+26.2. Offline build and all 42 tests passed. The [runtime excerpts](runtime.txt) contain the exact package hash. The same binary ran on all test clients and servers.

![Minecraft expansion preview](planner.png)

The [Minecraft probe](../../scripts/native/expansion) used a disposable V1.4 500-square world with a lock on region 0 0. A viewer could not schedule changes. An operator exported the [test project](example.oceanproject), merged it with remapped IDs, previewed and confirmed an eastward expansion. The preview predicted 320 new, 192 previously saved and 256 protected chunks, with 9 seconds estimated from 38 chunks/s. A server restart on a copy generated 320 in 12.228 s and drained lighting and tickets. Another startup recognized 1,344 managed chunks without regeneration.

The [offline NBT audit](../../scripts/native/expansion/audit.py) compared closed saves, checked the target mask against every position in the added strip, checked full status, light flags, skylight arrays and all four heightmaps across 80,000 columns and compared block states and biomes for 32 previously full boundary chunks. No locked chunk was a generation target. It did not compare every neighboring chunk or every light value.

A fresh 500 square took 20.126 s. The first transfer harness incorrectly expected a lock in that empty world and exited before import. After correcting the fixture check, a fresh client on a copy imported the package. Both records, Tideway and two registration points were verified in the saved JSON and NBT. Offline client profile warnings were expected.

Run python scripts/native/expansion_checks.py to check the package, binary differences and retained evidence. The original 4,000 and 20,000 benchmarks of 222.127 and 4,148.236 seconds remain historical creation evidence. Earlier releases cover unchanged features. This run did not measure those sizes or test multi-stage expansion, forced crashes, maximum package size or other modpacks.
