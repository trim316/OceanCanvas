# V1.1 Control Center validation

[Runtime source](https://github.com/trim316/OceanCanvas/tree/ef96f9041d505e46a468012b87dec967469a57e4) · [Install](../../release/v1.1/README.md) · [V1.0 generation evidence](../native-54.5/README.md)

The release JAR runs on Minecraft Java 26.2, Java 25, Fabric Loader 0.19.3 and Fabric API 0.157.0+26.2. The Gradle build passed 32 tests, including three region storage tests. Tests covered negative edges, stale revisions, unexpected file changes, batch validation, persisted zone membership and independent lock state.

- [Client and server](client.txt) used the V1.0 500-block save in a disposable directory. The test-only client drove the actual screen against a dedicated server. A non-operator tried both the packet and command. After promotion the client protected a cell, rejected a stale edit, changed GUI scale, closed and reopened the screen, protected and unlocked a rectangle, assigned two non-adjacent cells to Harbor and applied protection by name. It also checked coordinate input and the generation page. Mod Menu 20.0.1 was installed and its API factory opened the live screen.
- [Restart](restart.txt) checked the edited copy in a new server process without Mod Menu. A new read-only client saw both named regions and the single remaining lock.
- [Large map](large.txt) used a copy of the completed 4,000-block world without Mod Menu. The client inspected the map and zoomed from eight to four and back to eight regions across.
- [Original scale tests](../native-54.5/README.md) remain attributed to V1.0. scripts/native/control_center_checks.py compares all JAR entries after replacing only the embedded version string. The only differences allowed are the screen, Mod Menu adapter, manager network and edit payload, and region storage. No V1.1 overnight timing or new V1.0 project certification is claimed.

To reproduce, run ./gradlew build from the production-src directory using its wrapper. Use scripts/native/client/run.py with a new lab directory, a stopped stage folder with harness.gradle, the JAR and optionally the Mod Menu JAR. The restart test uses the stopped 500-block test directory as its base. Keep test mods outside player installations.

![In-game map](map.png)

![Persisted zone and protection](restart.png)
