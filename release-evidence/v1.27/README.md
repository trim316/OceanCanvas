# V1.27 overnight checks

[Production source](https://github.com/trim316/OceanCanvas/commit/d92566a80168c98e22b6be9e43f2bfbbcf42bcf4) built with Java 25. All 72 automated tests passed. See the [log extracts and hashes](results.json) and [release verifier](../../scripts/native/v127_checks.py).

- Fresh server, Minecraft Java 26.4.1 and Fabric Loader 0.20.1. Queued a check, verified the waiting state, cancelled and requeued during generation. The generator confirmed 1,024 chunks in 23.494 seconds. The deep report followed completion. It covered 185,856 columns in 726 chunks and excluded 124 partial and 174 occupied chunks. Zero flags or missing records.
- Completed 500-block copy. Rejected duplicate scheduling. A manual scan cancellation could not steal an active scheduled check. Stopped the server with the job still outstanding and restarted. The new process performed the survey, removed the job and saved one log entry. A third process returned the same timestamped report without running the job again. This exercised a controlled shutdown, not a simulated power failure.
- Recurring task. Confirmed the next due time was 1,440 minutes after completion, then cancelled it. The report remained available.
- Minecraft client. The test driver clicked through Generation and Overnight check, queued once, polled status and confirmed the coverage and zero issue count.

The 500-block runs exercised the new workflow. The [prior maximum-scale scan](../v1.25/) and [generation measurements](../v1.22/) apply to the unchanged reader and generator. The full overnight sequence was not timed on a 20,000-block world.

Reproduce with prepared stages, an empty destination for each run, Java 25, local Minecraft dependencies and the absolute path to the JAR.

    python scripts/native/overnight_checks.py D:/oc33release500 D:/newQueue JAR
    python scripts/native/overnight_checks.py D:/oc33release500 D:/newFresh JAR fresh
    python scripts/native/overnight_checks.py D:/oc33release500 D:/newDaily JAR recurring
    python scripts/native/multidimension/client.py D:/newClient D:/oc33release500 JAR overnight
