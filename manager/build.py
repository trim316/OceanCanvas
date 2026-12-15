from pathlib import Path
import subprocess, tempfile, sys

here = Path(__file__).resolve().parent
core = here.parent / "runtime-src/src/main/java/net/oceancanvas/v2"
output = here.parent / "release/manager-1.0/OceanCanvas-Manager.jar"
output.parent.mkdir(parents=True, exist_ok=True)
with tempfile.TemporaryDirectory() as build:
    files = [core/(name+".java") for name in ("CanvasGeometry","RegionJob","WorldArchive","BoundaryReferences")]
    subprocess.run(["javac","--release","25","-encoding","UTF-8","-d",build,*files,here/"WorldState.java",here/"Manager.java"],check=True)
    if "--check" in sys.argv:
        import zipfile
        with zipfile.ZipFile(output) as jar:
            expected = {f.relative_to(build).as_posix(): f.read_bytes() for f in Path(build).rglob("*.class")}
            if set(expected) != {s for s in jar.namelist() if s.endswith(".class")}:
                raise ValueError("Packaged class list differs from source")
            for name,data in expected.items():
                if jar.read(name) != data:
                    raise ValueError("Bytecode mismatch for "+name)
    else:
        subprocess.run(["jar","--create","--file",output,"--main-class","net.oceancanvas.v2.Manager","-C",build,"."],check=True)
    if "--test" in sys.argv or "--check" in sys.argv:
        subprocess.run(["javac","-cp",output,"-d",build,here/"ManagerTest.java"],check=True)
        import os
        subprocess.run(["java","-ea","-cp",str(output)+os.pathsep+build,"net.oceancanvas.v2.ManagerTest"],check=True)
