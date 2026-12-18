# V1.12 test scope

Minecraft Java 26.2 on Java 25 with Fabric Loader 0.19.3 and Fabric API 0.157.0+26.2. Source e05c5d6a2daa6be556d993a6bef3628c0c471bed. The installable JAR has SHA-256 7d9c90661156e58916aaa115034f1d56f18dc5654482e63ace9d99b26a31bf9c.

## Windows dedicated server

The selected lines in runtime.txt come from separate test worlds. Each diagnostic starts with a copy of a disposable 500-block world. The earlier packaged test binary had SHA-256 a8c5bc602af91597a6c469292ac476967afd203496809e1c4bfc19e325046a0d. Comparing every uncompressed JAR entry with the final package showed only net/oceancanvas/v2/LegacyRecords.class changed. The recovery engine, Minecraft hooks and transfer implementation are identical.

| Test | Observed result |
|---|---|
| transaction/run.py, crash and restart | JDI stopped the Minecraft JVM at entry to commit after a 25-chunk replacement. Five files rolled back. Water at 52 52 52 returned. The retry committed the donor terrain. |
| transaction/fault.py, torn | Truncated the live region to 4 KiB, corrupted the original manifest and primary region backup. Startup selected verified mirrors. The water check passed. |
| both | Corrupted both region copies. Startup refused before Done. Marker retained and target region byte-identical to pre-attempt state. |
| locked and retry | Windows denied replacement of the region after earlier files had been processed. The server refused to open. After releasing the lock, restarted a copy of that partially recovered world. The original block returned and a fresh transfer committed. |
| transaction/editions.py on the final package | 16 stores and 41 decoded and raw records. Imported one historical lock. Changed the nested route stop, rejected a stale token, then restored edition zero as edition two. Verified original conversion bytes, all 16 input files and edited JSON after shutdown. Empty schemas were included to test recognition. The suite does not cover every historical field or malformed database. |

## Scope of retained evidence

The earlier 4k and 20k results measure the original production generation engine. The release workflow checks those archived measurements and previous version evidence. No V1.12 full-scale timing, hardware power test, drive replacement or certification of all mod combinations is implied. Tests use offline copies and a dedicated server. This revision does not change the client UI.

## Ubuntu guest

[Actions run 50303138112](https://github.com/trim316/OceanCanvas/actions/runs/50303138112) ran the exact release JAR in a two-vCPU KVM guest. The 500-block world completed 1,024 chunks in 35.857 s. After backup, the fixture placed stone at 52 80 52, saved and started a one-chunk recovery. A debugger suspended Minecraft immediately before commit. The runner killed only its own QEMU child without guest shutdown, losing guest RAM and page cache. It booted the same guest disk.

For the first restart the test mounted a full 256 MiB tmpfs with copies of the live region files at the region path. The actual Minecraft rollback received ENOSPC. The journal remained armed and the target checksum stayed unchanged. After unmounting the temporary volume, Minecraft retried against the original interrupted disk, restored five files and verified stone via execute if block. See guest.txt for selected lines. This covers a virtual power cut before commit and a real filesystem capacity failure during rollback. It does not exercise controller caches, arbitrary cut points, loss of the entire drive or a physical host outage.
