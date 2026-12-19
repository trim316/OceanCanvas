from pathlib import Path
from zipfile import ZipFile
from candidate_verifier import verify_candidate
root=Path("release/v1.13")
jar,digest=verify_candidate(root,"v253.125.67.0","7d56e0d1b91bcae33ef586115a58752e20aba92a")
with ZipFile(jar) as archive:
    for name in ("TerrainStudy$Flood","PlanRegions","WorkspaceUpgrade","NativeCanvas"):
        assert "net/oceancanvas/v2/"+name+".class" in archive.namelist()
with ZipFile(root/"OceanCanvas-Studio-26.2.zip") as pack:
    for name in ("pack.mcmeta","data/oceancanvas/dimension/studio.json"):
        assert pack.read(name).decode().splitlines()==(Path("scripts/native/studio")/name).read_text().splitlines()
ev=Path("release-evidence/v1.13")
log=(ev/"runtime.txt").read_text()
for marker in ("SPILL PASS","HOLE PASS area=192.0","PLAN PASS","Imported workspace 3",
               "Restored workspace links 1","No missing workspace links","EXTERIOR_oceancanvas:studio",
               "EXTERIOR_minecraft:overworld","links "+digest,"zip "+digest):
    assert marker in log,marker
for marker in ("STUDIO_BUILD","ISOLATED","STUDIO_WATER","STUDIO_BIOME"):
    assert log.count(marker)>=4,marker
assert "lighting and 4 heightmaps" in (ev/"exterior.txt").read_text()
print("V1.13 server, client and Studio evidence matches",digest)
