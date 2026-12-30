"""Build a local source and binaries archive. No server state or game client."""
from pathlib import Path
import zipfile,re
root=Path(__file__).resolve().parents[1]
version=re.search(r'^version: ([0-9.]+)$',(root/'src/main/resources/plugin.yml').read_text(),re.M)[1]
target=root/f'Gunz-{version}.zip'
with zipfile.ZipFile(root/'dist/plugins/Gunz.jar') as plugin:
    assert plugin.read('plugin.yml')==(root/'src/main/resources/plugin.yml').read_bytes()
with zipfile.ZipFile(target,'w',zipfile.ZIP_DEFLATED) as z:
    for folder in ('src','client','datapack','inputs','tools','tests','docs','dist'):
        for f in sorted((root/folder).rglob('*')):
            if f.is_file() and '__pycache__' not in f.parts:
                z.write(f,'Gunz/'+str(f.relative_to(root)))
    for f in ['AGENTS.md','RUNBOOK.md','README.md','ROADMAP.md','GAME_RULES.md','TDM.md','BR.md','MAPS.md','WEAPONS.md','WEAPONS.csv','build.gradle.kts','settings.gradle.kts']:
        z.write(root/f,'Gunz/'+f)
with zipfile.ZipFile(target) as z:
    assert z.testzip() is None
    assert 'Gunz/dist/Gunz-FPS.jar' in z.namelist()
    print(target.name,len(z.namelist()),'files verified')
