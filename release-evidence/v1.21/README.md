## V1.21 validation and limits

Build v253.125.75.0 comes from [0697aab](https://github.com/trim316/OceanCanvas/commit/0697aab00c87ace905678bbe0a75fbdcd5472b8b). [Download evidence](https://github.com/trim316/OceanCanvas/releases/download/v1.21/OceanCanvas-V1.21-evidence.zip).

| Overworld width | Full, lit chunks | Time through completion receipt |
| --- | ---: | ---: |
| 500 | 1,024 | 17.240 s |
| 4,000 | 62,500 | 2 min 54.025 s |
| 5,000 | 98,596 | 5 min 18.125 s |
| 20,000 | 1,562,500 | 1 h 11 min 44.208 s |

These dedicated server measurements used seed 4182026, Java 25, a 5 GiB heap, ten active processors, view and simulation distances of two, the overnight profile and vegetation enabled. Times exclude startup and the independent disk audit. Performance depends on hardware and competing disk activity.

The maximum save passed checks across 400 million columns. The audit checked coordinates, ocean cells, four heightmaps and lighting. It excluded 1,199,179 obstructed or structure columns from the open-water sky profile. A separate restart found a monument and shipwreck, checked water, sand and biome, and verified protection, stale revision refusal and unlock. A smaller live recovery restored Ruby without changing Cove. Both dimensions retained their blocks after restart.

Client tests covered independent planning layers, expansion forecasts, Timeline transfer, a reference original and a journal screenshot. The migration test imported four historical workspace records. Test upgrades on copies. Unknown schemas, missing originals and arbitrary third-party databases are outside this evidence.

The 26.4.1 results cover maximum Overworld generation. Simultaneous maximum dimensions, boundary comparisons, guardian spawning and destructive fault tests from earlier versions remain historical evidence. The separate pinned Minecraft 26.2 restore campaign encountered a null block state at chunk index 28,226. Full replay remains unverified. This release does not certify the historical flattener or every original roadmap scenario.

Run `python scripts/native/port_checks.py` from the repository root to verify the published evidence.
