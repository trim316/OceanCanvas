# V1.10 verification

Source 463d446891142f2149a838929c99f169e4dc60f4. All four labs ran the exact release JAR with Minecraft Java 26.2 and Fabric Loader 0.19.3. See runtime.txt and audit.txt. The Python harnesses under scripts/native/recovery operate on disposable copies, clear test entities and require the Loom lab setup and nbtlib.

The shipwreck fixture used a stopped V1.7 grid world. The harness replaced the sealed chest contents in the trusted donor with seven diamonds and inserted one block and one fluid tick with 30,000 ticks remaining. It removed destination structure metadata and the chest, then tested a rejected partial structure, rejected stale token and successful two-chunk recovery. A second server reopened the save. Independent NBT checks verified the structure pieces, both references, chest contents, tick positions, types, priorities and remaining delay before and after restart. Tick execution at expiry and every block entity type were not tested. A separate double chest refused a partial selection, retained five emeralds and accepted a complete preview.

The workspace fixture contained one project and task, one journal entry, one Atlas feature, a route stop and a library bookmark. The restart harness checked the active project, task parent, titles, bookmark position and byte-identical original files in the ZIP. It tested stale confirmation and duplicate refusal. Auxiliary legacy stores were not individually tested.

The Minecraft client applied 150 percent scaling, identified one crossing, subtracted and intersected shifted polygons. Coordinates are block-rounded. The two result areas sum to 5,069.5 square blocks versus 5,062.5 originally. The earlier union, magnifier and solid rendering tests remain applicable.

Historical default generation results remain 222.127 seconds for 4,000 and 4,148.236 seconds for 20,000. Interrupted maximum expansion took 4,281.264 seconds after restart on V1.6. These measurements were not repeated on V1.10.
