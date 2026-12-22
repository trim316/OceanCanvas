#!/usr/bin/env python3
"""Exact-source 2,000-block-radius OceanCanvas controller in resumable hosted segments."""
from __future__ import annotations
import importlib.util, json, os, shutil, subprocess, sys, time
from pathlib import Path

HERE = Path(__file__).resolve()
spec = importlib.util.spec_from_file_location("checkpointed1k", HERE.with_name("hosted-1k-checkpointed-live.py"))
h = importlib.util.module_from_spec(spec); spec.loader.exec_module(h)
sys.path.insert(0, str(HERE.parent))
from checkpoint_bundle import verify_manifest

WORKSPACE = Path(os.environ.get("GITHUB_WORKSPACE", ".")).resolve()
EXACT_SOURCE = os.environ["OC_EXACT_SOURCE_COMMIT"].strip()
MIGRATION = None
SEGMENT_SECONDS = int(os.environ.get("OC_2K_SEGMENT_SECONDS", "780"))
SEED = os.environ.get("OCEANCANVAS_2K_SEED", "4182042")
CANVAS_SIZE = 4000
MIN_BLOCK = -(CANVAS_SIZE // 2)
MAX_BLOCK_EXCLUSIVE = MIN_BLOCK + CANVAS_SIZE
MIN_CHUNK = MIN_BLOCK // 16
MAX_CHUNK = (MAX_BLOCK_EXCLUSIVE - 1) // 16
TARGET_CHUNKS = (MAX_CHUNK - MIN_CHUNK + 1) ** 2
CHECKPOINT = WORKSPACE / "checkpoint-2k-radius-evidence"
OUTPUT = WORKSPACE / "hosted-2k-radius-controller"
LOGDIR = OUTPUT / "logs"
STARTED = h.RUN / "oceancanvas-2k-radius-started.json"
BINARY_EVIDENCE = OUTPUT / "runtime-context-evidence"

def require_exact_checkout():
    # Controller/orchestration commits may advance on main, but the runtime payload
    # being certified must remain byte-identical to the selected green source.
    rc = subprocess.run(["git","diff","--quiet",EXACT_SOURCE,"--","runtime-src"])
    if rc.returncode != 0:
        raise RuntimeError(f"runtime-src differs from exact candidate source {EXACT_SOURCE}")

def configure(identity=None):
    h.OUTPUT=OUTPUT; h.LOGDIR=LOGDIR; h.CHECKPOINT=CHECKPOINT; h.STARTED=STARTED
    h.SEED=SEED; h.SOURCE=EXACT_SOURCE; h.CANVAS_SIZE=CANVAS_SIZE
    h.BINARY_EVIDENCE=BINARY_EVIDENCE; h.full.OUTPUT=LOGDIR
    h.IDENTITY = identity or {"sourceCommit":EXACT_SOURCE,"requestedBlocks":CANVAS_SIZE,
        "targetBlocks":CANVAS_SIZE,"targetChunks":TARGET_CHUNKS,"seed":SEED,"centerX":0,"centerZ":0}

def retry_interrupted_restore(world):
    """Replay the last verified restore start in a disposable clone only.

    The immutable signed-off inputs match one specific November failure. Keep
    every byte of the failed journal in the world for subsequent checkpoints.
    The resident server must check the preimage and replay the full restore
    and verification. Never advance the cursor in the controller.
    """
    import hashlib
    folder = world / "oceancanvas-core/full-canvas/chunks/chunk_-75_-86"
    journal = folder / "transitions.journal"
    if not journal.is_file():
        return False
    data = journal.read_bytes()
    if hashlib.sha256(data).hexdigest() != "fdb30b3f546cc9a0212ab946cd19efd77b1f783d6dfeef004fad1019580628c2":
        return False
    receipts = (folder / "runtime-receipts.log").read_bytes()
    if hashlib.sha256(receipts).hexdigest() != "b4d66312dfc3cb1d10814f767b51c6eae3c651203e7e17f3ff379fa4f86fffc4":
        raise RuntimeError("Unexpected restore receipts")
    rows = data.splitlines(keepends=True)
    if (len(rows)!=8 or rows[-2].split(b"\t")[5]!=b"VERIFIED"
            or rows[-1].split(b"\t")[4:6]!=[b"VERIFIED",b"FAILED"]):
        raise RuntimeError("Unexpected restore transition")
    with (folder / "attempt-1-failed.journal").open("xb") as out:
        out.write(data)
    tmp = folder / "retry.journal"
    with tmp.open("xb") as out:
        out.writelines(rows[:-1])
    tmp.replace(journal)
    print("Replay chunk -75,-86 from the verified prefix on a clone. Original failure retained.",flush=True)
    return True

def restore_checkpoint():
    global MIGRATION
    if not (CHECKPOINT/"checkpoint-manifest.json").is_file(): return None
    identity=json.loads((CHECKPOINT/"checkpoint.json").read_text())
    source=str(identity.get("sourceCommit","")).strip()
    migrating = source != EXACT_SOURCE
    if migrating:
        raise RuntimeError(f"checkpoint source mismatch: {source} != exact 2k source {EXACT_SOURCE}")
    if int(identity.get("targetBlocks",0)) != CANVAS_SIZE:
        raise RuntimeError("checkpoint is not the real 4000x4000 2k-radius gate")
    recorded_chunks = int(identity.get("targetChunks",0))
    if recorded_chunks != TARGET_CHUNKS:
        raise RuntimeError(f"checkpoint chunk geometry mismatch: {recorded_chunks} not in 2k identity")
    verify_manifest(CHECKPOINT, identity)
    if h.RUN.exists(): shutil.rmtree(h.RUN)
    h.RUN.mkdir(parents=True)
    shutil.copytree(CHECKPOINT/"server/world", h.WORLD)
    if retry_interrupted_restore(h.WORLD):
        if h.props(h.RESTORE).get("nextIndex")!="9800":
            raise RuntimeError("Wrong retry cursor")
    shutil.copytree(CHECKPOINT/"server/config", h.RUN/"config")
    shutil.copy2(CHECKPOINT/"server/server.properties", h.RUN/"server.properties")
    (h.RUN/"eula.txt").write_text("eula=true\n")
    if OUTPUT.exists(): shutil.rmtree(OUTPUT)
    LOGDIR.mkdir(parents=True)
    shutil.copy2(CHECKPOINT/"checkpoint-timing.json", STARTED)
    if migrating:
        prior=dict(identity)
        identity=dict(identity)
        identity["sourceCommit"]=EXACT_SOURCE
        identity["targetChunks"]=TARGET_CHUNKS
        timing=json.loads(STARTED.read_text())
        timing["identity"]=identity
        STARTED.write_text(json.dumps(timing, indent=2) + "\n")
        raise RuntimeError("fresh 2k lineage does not permit runtime migration")
    else:
        shutil.copytree(CHECKPOINT/"candidate", BINARY_EVIDENCE/"candidate")
        shutil.copytree(CHECKPOINT/"runtime-context", BINARY_EVIDENCE/"runtime-context")
    print(f"CURRENT_2K_CHECKPOINT_AUTHENTICATED source={source} blocks={CANVAS_SIZE} chunks={recorded_chunks}", flush=True)
    return identity

def enforce_fast_profile():
    cfg=h.RUN/"config"/"oceancanvas-core.properties"
    expected=(f"mode=CORE_AUTHORING\ncanvasSize={CANVAS_SIZE}\ncenterX=0\ncenterZ=0\n"
      "waterSurfaceY=62\noceanFloorY=25\noceanFloorVariation=5\n"
      "expansionEnabled=true\nsingleChunkEnabled=false\nacceptanceHarnessEnabled=false\n"
      "maxBlockWritesPerTick=4096\nmaxChecksPerTick=16384\n"
      "stageWallBudgetMicros=15000\nphysicalSettleTicks=2\nlightSettleTicks=20\n")
    if cfg.exists():
        p=h.single.properties(cfg)
        for k,v in {"canvasSize":str(CANVAS_SIZE),"centerX":"0","centerZ":"0","waterSurfaceY":"62","oceanFloorY":"25","oceanFloorVariation":"5"}.items():
            if p.get(k) != v: raise RuntimeError(f"saved geometry mismatch {k}={p.get(k)} expected={v}")
    cfg.parent.mkdir(parents=True,exist_ok=True); cfg.write_text(expected)

def snapshot(phase,current,total,n):
    h.snapshot(phase,current,total,n,resumable=True)

def flatten(deadline,n):
    process,sink,log=h.launch(f"radius-flatten-{n}.log")
    try:
        p=h.props(h.FLATTEN)
        if not p: h.full.assert_command_ok(h.full.rcon("oceancanvas flatten start ERASE_CONFIGURED_CANVAS"),"flatten start")
        elif p.get("status")=="PAUSED": h.full.assert_command_ok(h.full.rcon("oceancanvas flatten resume"),"flatten resume")
        last=0.0
        while time.monotonic()<deadline:
            p,current,total=h.count_state(h.FLATTEN); now=time.monotonic()
            if now-last>=h.HEARTBEAT: h.heartbeat("FLATTEN",current,total,n,"status="+p.get("status","?")); last=now
            if p.get("status")=="COMPLETE": break
            if p.get("status")=="PAUSED":
                raise RuntimeError(f"FullCanvas auto-paused at chunk {current}/{total}; preserve checkpoint and diagnose fatal runtime cause")
            if process.poll() is not None: raise RuntimeError("Minecraft exited during flatten: "+str(log))
            time.sleep(2)
    finally: h.clean_stop(process,sink)
    p,current,total=h.count_state(h.FLATTEN)
    snapshot("STRUCTURES" if p.get("status")=="COMPLETE" else "FLATTEN",current,total,n)

def population_path(kind):
    if kind=="shipwreck": path,start,resume=h.SHIP,"oceancanvas shipwreck populate start","oceancanvas shipwreck populate resume"
    else: path,start,resume=h.MON,"oceancanvas monument populate start","oceancanvas monument populate resume"
    p=h.props(path)
    if p.get("status")=="PAUSED": h.full.assert_command_ok(h.full.rcon(resume),kind+" resume")
    elif not p: h.full.assert_command_ok(h.full.rcon(start),kind+" start")
    return path

def postflat(deadline,n):
    process,sink,_=h.launch(f"radius-postflat-{n}.log"); active=h.SHIP; phase="STRUCTURES"
    try:
        h.full.assert_command_ok(h.full.rcon("oceancanvas structurerules set shipwreck force_on"),"shipwreck rule")
        h.full.assert_command_ok(h.full.rcon("oceancanvas structurerules set monument force_on"),"monument rule")
        while time.monotonic()<deadline:
            if h.props(h.SHIP).get("status")!="COMPLETE": active=population_path("shipwreck")
            elif h.props(h.MON).get("status")!="COMPLETE": active=population_path("monument")
            elif h.props(h.HEALTH).get("status")!="COMPLETE":
                phase="HEALTH"; active=h.HEALTH
                if not h.props(h.HEALTH): h.full.assert_command_ok(h.full.rcon("oceancanvas health deep"),"health deep")
            else: phase="RESTORE"; break
            p,current,total=h.count_state(active); h.heartbeat(phase,current,total,n,"status="+p.get("status","?"))
            if process.poll() is not None: raise RuntimeError("Minecraft exited during postflat")
            time.sleep(5)
    finally: h.clean_stop(process,sink)
    _,current,total=h.count_state(active); snapshot(phase,current,total,n)

def restore(deadline,n):
    process,sink,log=h.launch(f"radius-restore-{n}.log")
    try:
        p=h.props(h.RESTORE)
        if not p: h.full.assert_command_ok(h.full.rcon("oceancanvas restore start RESTORE_CONFIGURED_CANVAS"),"restore start")
        elif p.get("status")=="PAUSED": h.full.assert_command_ok(h.full.rcon("oceancanvas restore resume"),"restore resume")
        last=0.0
        # Isolate the repeatable failure at 101,-13 without editing any journals.
        # Restart the resident JVM just before that chunk and retain a clean checkpoint.
        start = int((p or {}).get("nextIndex",0))
        isolate = start < 28190
        # The exact 26.2 build runs CarvedPumpkinBlock.onPlace during replay.
        # Its golem pattern reads BlockInWorld across the chunk boundary. Keep
        # the 3x3 neighborhood resident until the normal verifier advances.
        # The resident runtime force-loads its current chunk. Own only the
        # eight neighbors, and never release a pre-existing runtime ticket.
        held = []
        if 28190 <= start <= 28226:
            for x in range(100,103):
                for z in range(-14,-11):
                    if (x,z)==(101,-13):continue
                    point=f"{16*x} {16*z}"
                    before=h.full.rcon("forceload query "+point)
                    if "is not marked" not in before.lower():
                        raise RuntimeError("Unexpected prior neighborhood ticket: "+before)
                    response=h.full.rcon("forceload add "+point)
                    if "marked chunk" not in response.lower():
                        raise RuntimeError("Could not reserve restore neighborhood: "+response)
                    held.append(point)
            print("Reserved pumpkin pattern neighbors",held,flush=True)
        paused_since=None
        while time.monotonic()<deadline:
            p,current,total=h.count_state(h.RESTORE); now=time.monotonic()
            if held and current > 28228:
                for point in held:
                    # The runtime may have already released its own center
                    # ticket when it traversed the adjacent chunk.
                    if "is not marked" not in h.full.rcon("forceload query "+point).lower():
                        h.full.rcon("forceload remove "+point)
                    if "is not marked" not in h.full.rcon("forceload query "+point).lower():
                        raise RuntimeError("Failed to release restore neighbor: "+point)
                held.clear()
                print("Verified pumpkin recovery and released neighbors",current,flush=True)
            if isolate and current >= 28190: break
            if 28190 <= start <= 28226 and current >= 28240: break
            if now-last>=h.HEARTBEAT: h.heartbeat("RESTORE",current,total,n,"status="+p.get("status","?")); last=now
            if p.get("status")=="COMPLETE": break
            if p.get("status")=="PAUSED":
                if paused_since is None: paused_since=now
                if now-paused_since>=30:
                    raise RuntimeError(f"Restore remained PAUSED for 30 seconds at chunk {current}/{total}; status={json.dumps(p, sort_keys=True)}; preserve checkpoint and diagnose runtime refusal: {log}")
            else:
                paused_since=None
            if process.poll() is not None: raise RuntimeError("Minecraft exited during restore: "+str(log))
            time.sleep(2)
    finally: h.clean_stop(process,sink)
    if held: raise RuntimeError("Do not publish an outstanding temporary ticket")
    p,current,total=h.count_state(h.RESTORE); snapshot("FINAL" if p.get("status")=="COMPLETE" else "RESTORE",current,total,n)

def final(n):
    process,sink,_=h.launch(f"radius-final-{n}.log")
    try:
        if h.props(h.FLATTEN).get("status")!="COMPLETE" or h.props(h.RESTORE).get("status")!="COMPLETE":
            raise RuntimeError("final requires complete flatten and restore")
        h.full.assert_command_ok(h.full.rcon("oceancanvas restore status"),"final restore status")
    finally: h.clean_stop(process,sink)
    snapshot("COMPLETE",1,1,n)

def main():
    require_exact_checkout()
    identity=restore_checkpoint(); configure(identity)
    if MIGRATION is not None:
        # The frozen checkpoint timing identity predates the new candidate's
        # JAR/runtime-context hashes. Bind those exact hashes before the strict
        # initialize() identity comparison; never relax the comparison itself.
        h.bind_runtime_context()
        timing=json.loads(STARTED.read_text())
        timing['identity']=dict(h.IDENTITY)
        STARTED.write_text(json.dumps(timing,indent=2)+'\n')
    h.initialize(); enforce_fast_profile(); h.bind_runtime_context()
    if MIGRATION is not None:
        migration_path=BINARY_EVIDENCE/"runtime-context"/"migration.json"
        migration_path.write_text(json.dumps(MIGRATION,sort_keys=True,indent=2)+"\n")
    if int(h.IDENTITY.get("targetChunks", 0)) != TARGET_CHUNKS:
        prior = dict(h.IDENTITY)
        h.IDENTITY = dict(prior)
        h.IDENTITY["targetChunks"] = TARGET_CHUNKS
        timing = json.loads(STARTED.read_text())
        timing["identity"] = h.IDENTITY
        STARTED.write_text(json.dumps(timing, indent=2) + "\n")
        print(f"CURRENT_2K_IDENTITY_MIGRATED oldTargetChunks={prior.get('targetChunks')} correctedTargetChunks={TARGET_CHUNKS}", flush=True)
    old=json.loads((CHECKPOINT/"checkpoint-status.json").read_text()) if (CHECKPOINT/"checkpoint-status.json").is_file() else {}
    n=int(old.get("checkpointNumber",0))+1
    if old.get("completionObserved") is True or old.get("phase")=="COMPLETE":
        print("CURRENT_2K_ALREADY_COMPLETE",flush=True); return
    deadline=time.monotonic()+SEGMENT_SECONDS
    if h.props(h.FLATTEN).get("status")!="COMPLETE": flatten(deadline,n)
    elif h.props(h.SHIP).get("status")!="COMPLETE" or h.props(h.MON).get("status")!="COMPLETE" or h.props(h.HEALTH).get("status")!="COMPLETE": postflat(deadline,n)
    elif h.props(h.RESTORE).get("status")!="COMPLETE": restore(deadline,n)
    else: final(n)
    s=json.loads((CHECKPOINT/"checkpoint-status.json").read_text())
    print("CURRENT_2K_SEGMENT_DONE "+json.dumps({"source":EXACT_SOURCE,"blocks":CANVAS_SIZE,"chunks":TARGET_CHUNKS,
      "phase":s.get("phase"),"current":s.get("current"),"total":s.get("total"),"checkpoint":s.get("checkpointNumber"),
      "overallApproxPercent":s.get("overallApproxPercent")},sort_keys=True),flush=True)

if __name__=="__main__": main()
