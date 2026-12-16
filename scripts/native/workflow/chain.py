"""Run from checkout with an unused lab directory, Loom fixture and tested JAR."""
from pathlib import Path
import subprocess, sys, re, hashlib, zipfile, shutil
root,base,jar=map(Path,sys.argv[1:])
root.mkdir()
def run(*args,ok=True):
    result=subprocess.run(args,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,text=True)
    print(result.stdout,flush=True)
    assert (result.returncode==0)==ok
    return result.stdout
def tool(name,*args,ok=True):
    return run("java","-cp",jar,"net.oceancanvas.v2."+name,*args,ok=ok)
def server(name,*source):
    run(sys.executable,Path(__file__).with_name("server.py"),root/name,base,jar,*source)
    return root/name/"world"
world=server("fresh")
for name,text in [("mixed","vanilla 3 3 4 4\nrewipe -2 -5 -1 -5"),("back","rewipe 3 3 4 4")]:
    archive=root/(name+".zip")
    plan=root/(name+".txt")
    dest=root/(name+"-prepared")
    plan.write_text(text)
    tool("WorldArchive","backup",world,archive)
    original=hashlib.sha256(archive.read_bytes()).digest()
    if name=="mixed":
        locked=root/"locked.zip"
        shutil.copyfile(archive,locked)
        with zipfile.ZipFile(locked,"a") as f:f.writestr("oceancanvas-native/protected.regions","0 0\n")
        assert "Protected" in tool("ChunkJob",locked,dest,plan,ok=False)
    token=re.search(r'REPLACE-[a-f0-9]+',tool("ChunkJob",archive,dest,plan))[0]
    plan.write_text(text+"\n#changed")
    assert "Stale" in tool("ChunkJob",archive,dest,plan,token,ok=False)
    plan.write_text(text)
    tool("ChunkJob",archive,dest,plan,token)
    assert hashlib.sha256(archive.read_bytes()).digest()==original
    world=server(name,dest)
    native=world/"oceancanvas-native"
    assert not (native/"chunks.pending").exists()
    assert any(("verifiedFullAndLit="+("6" if name=="mixed" else "4")) in p.read_text() for p in native.glob("workflow-*.txt"))
print("CHAIN PASS")
