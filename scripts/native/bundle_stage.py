"""Archive receipts from a verified stopped stage. Keep original machine paths local."""
import hashlib
import json
import sys
from pathlib import Path
from zipfile import ZipFile, ZIP_DEFLATED

def sha(raw):
    return hashlib.sha256(raw).hexdigest()

def pack(root, folder, restart=None):
    report=json.loads((folder/'report.json').read_bytes())
    raw=(root/'console.log').read_bytes()
    if sha(raw)!=report['generationLogSha256']:
        raise ValueError('Different generation log')
    files={'console.log':raw}
    for key in ['creation.intent','creation.saved']:
        data=(root/'world/oceancanvas-native'/key).read_bytes()
        if sha(data)!=report['properties']['creationSha256']:
            raise ValueError('Wrong creation record')
        files[key]=data
    if restart:
        if (restart/'world/oceancanvas-native/creation.saved').read_bytes()!=files['creation.saved']:
            raise ValueError('Wrong restart world')
        files['restart.log']=(restart/'restart.log').read_bytes()
    for original in (True,False):
        with ZipFile(folder/('runtime.zip' if original else 'diagnostics.zip'),'w',ZIP_DEFLATED) as z:
            for name,raw in files.items():
                if not original and name.endswith('.log'):
                    raw=b''.join(line for line in raw.splitlines(True) if not any(t in line.lower()
                        for t in (b'users/',b'users\\',b'gamedir=',b'password=',b'access_token')))
                    z.writestr(name+'.sha256',sha(raw))
                z.writestr(name,raw)
    print(folder,sha((folder/'diagnostics.zip').read_bytes()))

if __name__=='__main__':
    pack(*map(Path,sys.argv[1:]))
