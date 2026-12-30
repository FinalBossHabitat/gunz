import tempfile,sys,json
from pathlib import Path
root=Path(__file__).resolve().parents[1]
sys.path.insert(0,str(root/'tools'))
from install_fps import install
with tempfile.TemporaryDirectory() as d:
    path=Path(d)/'launcher_profiles.json'
    original=b'{"profiles":{"base":{"type":"latest-release"}},"other":1}'
    path.write_bytes(original)
    jar=root/'dist/Gunz-FPS.jar'
    assert install(path,jar)
    result=json.loads(path.read_text())
    custom=result['profiles'].pop('gunzfps2641')
    assert result==json.loads(original) and str(jar) in custom['javaArgs']
    assert custom['lastVersionId']=='26.4.1' and next(path.parent.glob('*.bak')).read_bytes()==original
    assert not install(path,jar)
print('Isolated launcher profile, backup and repeat installation OK')
