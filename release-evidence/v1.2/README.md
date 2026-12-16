# OceanCanvas V1.2 validation

[Runtime source](https://github.com/trim316/OceanCanvas/tree/cc16ebe2a17449d22b64c24035e07626ba38e995) · [Installation and use](../../release/v1.2/README.md) · [GitHub build](https://github.com/trim316/OceanCanvas/actions/runs/49824013516)

The release uses Java 25, Minecraft 26.2, Fabric Loader 0.19.3 and Fabric API 0.157.0+26.2. The production build passed 33 tests. The installed mod and client were checked against the release hash. Test-only probes are excluded from the JAR.

## In-game tests

The [runtime excerpts](runtime.txt) cover a disposable restore of a 4,000-block vegetated archive. A server fixture substituted gravel at 0 40 0, removed a monument sea lantern at -299 49 -302, placed obsidian beside it and created a terrain state without its processed marker. A multiplayer client opened the Control Center before operator promotion, then exercised the health controls as an operator.

- The [exported report](diagnostics.txt) identified the changed floor column among 20,736 columns across 81 loaded chunks and the single missing seal.
- In-game previews showed one seal and one missing structure block with one occupied difference. Confirmations repaired both. The harness separately restored the floor with setblock. The repeat scan reported zero differences.
- Adding a protection record outside the running server triggered read-only mode. This fixture change was made directly in the disposable lab after the original polling period elapsed. The reproduction script now keeps polling for the full test window.
- A new server process loaded the repaired sea lantern, retained the obsidian edit and reported a healthy ledger. A separate 500-block client run with Mod Menu exercised the updated network protocol, permissions, stale edits, zoom-independent selection, zone lookup, scaling and focus.

![World Health with one flagged column](flagged.png)

![Structure preview](preview.png)

![Rescan after repairs](clean.png)

## Evidence reuse

The [new 500-block run](generation.txt) completed 1,024 chunks in 20.263 seconds. The [save audit](save-audit.txt) checked all 250,000 columns. The telemetry checker warns about the missing legacy LIGHT-DIAG summary. The independent audit includes open-water skylight and lateral sky support.

The [4k and 20k benchmarks](../native-54.5/README.md) are V1.0 measurements. V1.2 changes completed-save checks in NativeCanvas and recovery and UI classes. Generation logic and scheduling are unchanged. The earlier [map evidence](../v1.1/README.md) remains available. No fresh V1.2 overnight claim is made.

Run python scripts/native/health_checks.py to verify the package, scope of binary changes and retained results. The scripts/native/health harness requires cached Loom assets, an unused lab directory, a 4k native stage directory, the JAR and the specific pre-damage vegetated archive. Never load the test fixtures in a player world.
