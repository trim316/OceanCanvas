# V1.28 validation

V1.28 adds 16 × 16 chunk protection for historical imports and restart checkpoints for scheduled deep surveys. On this build, ordered generation took 292.603 seconds for 4,000 × 4,000 and 5,089.992 seconds for 20,000 × 20,000. The 20K scan checked 389,464,064 columns with no missing records or flagged issues.

Older versions ignore imported chunk locks. Keep a complete pre-upgrade backup. Importing locks does not restore owners, permissions, biome overrides or historical jobs. Missing media still needs an original file. Exterior decoration can vary with vanilla scheduling.

Source df0b3c6801698465c53df7f3a0498c8a14396a62. The [selected log events](results.json) include binary and log hashes. Run python scripts/native/v128_checks.py from the checkout. The production Gradle build passed 75 tests.

Both fresh Fabric 26.4.1 servers used seed 4182026, one background worker, ten active processors, 5 GiB heap and vegetation. The overnight queue was cancelled and requeued before generation completed. Both scheduled scans found zero issues and zero missing records. The complete 20K Gradle run took 2 h 48 min 57 s including startup and shutdown. The 41,156 exclusions are outside the uniform ocean comparison. The check does not inspect every block or validate every structure.

In a separate 500-block world a controlled shutdown interrupted the scan. A second JVM resumed at record 323 of 1,024. A third read the saved report. This exercise did not simulate a power outage. The client preview and confirmation added two locks. A separate server test covered a concave polygon, packed coordinates, a run, an inactive zone, structure bounds, stale confirmation, malformed data and restart. It compared every persisted mask bit against the expected 20 chunks. These tests do not exercise every possible edit tool with locks.
