# V1.15 Minecraft validation

Source c561d1d59f4c48da1e57aeddf0ef24c15a3ca580. Minecraft Java 26.2 on Fabric, Java 25. Production tests passed 55 of 55. The runtime excerpts identify the installed JAR by SHA-256 for each disposable lab. Run scripts/native/multidimension_checks.py at the repository root to check the artifact and evidence together.

## Maximum Studio

The max lab added a fresh Studio to a copy of the completed 20,000-square Overworld, with vegetation on, overnight profile, seed 4182026, view and simulation distances 2, 5 GiB heap and 10 active processors. No concurrent pregen, locks, zone policies or retained positions. Wall time from sending the confirmed pregen command to observing COMPLETE was 4,450 seconds including checkpoints. Manual flush and shutdown followed. The server logged 96 delay warnings, up to 72,450 ms, with max-tick-time=120000. Process telemetry was unavailable at startup. Studio region files occupied 6,768,222,208 bytes.

The benchmark used the max binary listed in runtime.txt. Its StudioCanvas.tick disassembly matches the final JAR after normalizing constant-pool indices and whitespace. NativeCanvas.class was unchanged. Later edits added folder policies, preview integrity checks, project migration and client controls. This is a scheduler measurement under the stated conditions. Generation with active policies or several simultaneous maximum jobs has no such measurement.

After shutdown, scripts/native/check_native_save.py ran with --studio against the saved world. It checks the signed state, coordinates, full status, light flag, ocean cells and heightmap array signatures for every target chunk, plus sky profiles and sampled NBT. This does not inspect the contents of every container or prove all gameplay behavior. The reopen lab used the final binary on a separate copy to verify COMPLETE and water at Y=55 at the center and opposite boundary corners.

## Additional dimensions and migration

- a, b and c exercised creation, restart, Ruby and Cove generation, protected folders, inherited unlock refusal, clearing rules and keeping locks, plus restart after Cove expansion. The 144 added positions were all retained. V1.14 covers fresh Studio expansion.
- old used V1.14 to import the historical fixture. links restored structured fields on upgrade and checked repeat detection. The fresh import also preserved the original source bytes and allowed a checklist update.
- ui exercised name selection, protection confirmation and local image recovery in the Minecraft client. The ui and links binary differs from the final build only in StudioCanvas.class.
- final replaced a changed Ruby block from a backup and confirmed the Cove block at identical coordinates was intact. The final and reopen hashes must match the published JAR.

The earlier native performance, recovery, planning and Studio evidence is retained with its original build identities. Older runs do not establish support for arbitrary third-party save formats.
