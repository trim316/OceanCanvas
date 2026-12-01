# Fast execution protocol
Supplement V2_MASTER_PLAN.md; all acceptance requirements remain binding.
## Critical path
Native fixture PASS at 103c6bc, run 46758479219. Next deliverable: a playable disposable ocean world, exact exterior comparison, save/reopen and measured generation. Build the smallest vertical slice, not another detached abstraction. Use 1, 16, 256 chunks as progressive gates; only scale when evidence supports it.
## Independent lanes
A: native chunk lifecycle, metadata, lighting and benchmark (critical path).
B: pure protection/admission, durable operation state and restart tests.
C: pure deterministic structure policy and distribution tests.
D: immutable operation specification, progress/cancel interfaces and command contract.
Use disjoint files or isolated branches; coordinate shared contracts before integration. Do not claim parallel workers unless actually running. Prefer cohesive implementation+test changes over tiny documentation commits. While CI runs, advance an independent lane. Merge only compatible verified changes.
## Validation
Use targeted regressions for local changes, mandatory Gradle check for integration, disposable world tests for runtime behavior. Proposed budgets: unit seconds, native 2 min, small world 5 min, screening 10 min; investigate overruns, never waive correctness. Cache only evidence with matching relevant source/config. No full-scale qualification until feasibility. Free public CI only; no personal worlds or extra spending.
## Recovery and throughput
Every scheduled iteration inspect branch HEAD and actual branch Actions runs/jobs/logs. Resolve failed or stalled work, implement a cohesive package, commit and verify where possible. No status-only iterations if safe work exists. After two same-cause failures change approach. Record exact blocker and pursue independent work. No redundant full-scale tests or blind retries. Escalate only permission, safety, budget or scope decisions.
## Milestones
1 native section correctness PASS (103c6bc)
2 playable ocean chunk
3 256 contiguous correct chunks
4 vanilla exterior
5 save/reopen
6 protection/restart
7 rewipe/restore
8 structure policies
9 4k square under 10 min
10 20k square overnight
11 installable qualified release
Track evidence SHA, run, duration and limitations for each. Track time since substantive commit, failure age, repeated failures and user intervention. Do not infer percent completion from milestone count. Keep main untouched; no publishing without approval.
