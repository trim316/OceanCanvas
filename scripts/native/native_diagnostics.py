"""Validate native server observations and retained evidence for one binary."""
import hashlib
import sys
import json
from pathlib import Path
import re
import tempfile
import zipfile
from candidate_verifier import verify_candidate

if not __debug__:
    raise RuntimeError("Run without -O")

release = Path('release/archive-54.3')
evidence = Path('release-evidence/native-54.3')
build = 'v253.125.54.3'
source = 'd6b1b4f55ed903d8761584b101500471690bfc99'
jar = release / 'OceanCanvas-26.2-1.0.jar'
restart_sha='b2dd2d235b6ee7663ca203db39fd1c233a683e52c9489187164c0737236b0fc1'
integrated='--integrated' in sys.argv
if integrated:
    release=Path('release/26.2-v253.125.54.5')
    evidence=Path('release-evidence/native-54.5')
    build='v253.125.54.5'
    source='44b756de3ff70fe066c0ec49a409728e7399e79d'
    jar=release/f'oceancanvas-26.2-{build}.jar'
    restart_sha='470c57f0a146660648b5f7a01d71998abe3effe42ef30f1ac7343a802b55e3cf'
def digest(raw):
    return hashlib.sha256(raw).hexdigest()

with tempfile.TemporaryDirectory() as tmp:
    candidate = Path(tmp)
    for name in ['candidate.properties', 'JAR-SHA256.txt']:
        (candidate/name).write_bytes((release/name).read_bytes())
    (candidate/f'oceancanvas-26.2-{build}.jar').write_bytes(jar.read_bytes())
    _, sha = verify_candidate(candidate, build, source)

if integrated:
    assert sha=='6159b124f66067ecd6a60b5d94bf7e4a396820b53bd407e590307dfd1070d200'
    with zipfile.ZipFile(jar) as z:
        assert z.testzip() is None
        for cls in ('mod/gui/NativeManagerScreen','v2/ManagerNetwork','v2/RegionProtection','v2/Manager','v2/WorldArchive','v2/RegionJob'):
            assert 'net/oceancanvas/'+cls+'.class' in z.namelist()
        assert not any(n.endswith(('MapTest.class','ProjectAudit.class','ManagerTest.class','GuardianTest.class')) for n in z.namelist())
    game=(evidence/'gameplay.txt').read_text()
    for mark in ('PROBE PASS live operator','Protected or restored region','PASS repair phase 2',
                 'shipwreck_treasure','minecraft:diamond','PASS vanilla','PASS rewipe','new_guardians=1'):
        assert mark in game,mark
    project=(evidence/'certification/final.txt').read_text()
    assert project.count('OC_PROJECT_GATE ') == 10
    verdict = re.search(r'OC_PROJECT_READY (true|false)',project)
    assert verdict and verdict[1]=='true'
    for i in range(1,11):
        assert project.count(f'OC_PROJECT_GATE OC-R{i:03} PASS ')==1
    print('Integrated gameplay evidence checked. Project readiness:',verdict[1])

seen = set()
for width, count in [(500,1024),(4000,62500),(5000,98596),(20000,1562500)]:
    folder = evidence / str(width)
    report = json.loads((folder/'report.json').read_bytes())
    t = report['telemetry']
    props = report['properties']
    bundle = folder/'observations.zip'
    audit = (folder/'save-audit.txt').read_bytes().replace(b'\r\n', b'\n')
    assert digest(bundle.read_bytes()) == report['observationsSha256']
    assert digest(audit) == report['auditSha256']
    with zipfile.ZipFile(bundle) as z:
        pairs = z.read('generation.properties').decode('latin1').splitlines()
        assert props == dict(s.split('=',1) for s in pairs if s and not s.startswith('#'))
    assert props['jarSha256'] == sha and props['build'] == build
    assert props['worldUuid'] == t['world_uuid'] and props['worldUuid'] not in seen
    seen.add(props['worldUuid'])
    assert props['outstandingTickets'] == props['outstandingChunks'] == '0'
    assert int(props['verifiedFullAndLit']) == t['authoritative_completion_chunks'] == count
    assert int(props['widthBlocks']) == width and t['start_size_blocks'] == [width,width]
    assert t['passed'] is True and t['failures'] == [] and t['post_job_integrity_summaries'] == 1
    assert t['structured_done_seen'] and t['structured_start_seen']
    assert t['builds_seen'] == [build] and t['start_center_blocks'] == [0,0]
    assert all(t[k] == 0 for k in ('ocean_canvas_errors','backlog_regressions',
        'save_quit_ticket_failures','throughput_risk_alarms'))
    assert 0 < int(props['elapsedMillis']) <= report['elapsedThroughReceiptMs']
    if width == 4000:
        assert report['elapsedThroughReceiptMs'] < 600000
    if width == 20000:
        assert report['elapsedThroughReceiptMs'] < 28800000
    assert f'PASS {count} FULL' in audit.decode() and f'{width**2} columns' in audit.decode()
    original = '--original' in sys.argv
    with zipfile.ZipFile(folder/('runtime.zip' if original else 'diagnostics.zip')) as z:
        data = z.read('console.log')
        assert report['generationLogSha256'] == t['log_sha256']
        expected = t['log_sha256'] if original else z.read('console.log.sha256').decode()
        assert digest(data) == expected
        log = data.decode()
        assert 'Loading Minecraft 26.2 with Fabric Loader 0.19.3' in log
        assert 'fabric-api 0.157.0+26.2' in log and f'OC native READY 0/{count}' in log
        assert 'OC halted' not in log and '[Server thread/ERROR]' not in log
        assert 'pendingLight=0 activeRelightTickets=0 path=native' in log
        assert re.search(r'OC edge light verification checked=[1-9]\d* rechecks=\d+ outstanding=0',log)
        assert 'All dimensions are saved' in log.split('PREGEN-ACCEPTANCE-DONE')[1]
        assert 'BUILD SUCCESSFUL' in log
        assert digest(z.read('creation.saved')) == props['creationSha256']
        assert z.read('creation.saved') == z.read('creation.intent')
        if width == 20000:
            restart = z.read('restart.log')
            assert digest(restart) == (z.read('restart.log.sha256').decode() if not original else restart_sha)
            if integrated:
                for mark in ('nearest minecraft:monument','nearest minecraft:shipwreck','Region -20 -20 protected',
                             'Stale selection','Region -20 -20 unlocked'):
                    assert mark.encode() in restart
            assert b'PREGEN-ACCEPTANCE-START' not in restart
            for mark in ['OC native COMPLETE 1562500/1562500 queued=0','OC-WATER-PASS',
                         'OC-FLOOR-PASS','OC-BIOME-PASS','BUILD SUCCESSFUL']:
                assert mark.encode() in restart
    print('Native server checks passed',width,props['worldUuid'],props['elapsedMillis'],sha)
