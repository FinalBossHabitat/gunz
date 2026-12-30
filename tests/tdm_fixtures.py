"""Check the server data and every original TDM block-model dependency."""
import json,re,zipfile
from pathlib import Path
root=Path(__file__).resolve().parents[1]
with zipfile.ZipFile(root/'dist/plugins/Gunz.jar') as jar:
    raw=jar.read('tdm-fixtures.json')
    assert not any(k in raw for k in (b'clickEvent',b'run_command',b'hoverEvent',b'command_block'))
    data=json.loads(raw)
    fixtures={(b['x'],b['y'],b['z']):b for b in data}
    assert len(fixtures)==len(data)
    assert sum('front' in b for b in data)==327 and sum('slots' in b for b in data)==163
    for sign in (-1,1):
        for offset in (2,22):
            for x in range(offset,offset+16,2):
                slots=fixtures[sign*x,1,20]['slots']
                assert bool(slots)==(sign*x not in (-30,-28,-26,-24))
    assert fixtures[-16,3,26]['front']['lines'][0]['extra'][0]['text']=='어썰트맨'
    assert fixtures[-16,1,20]['slots']['0']=='HK233'
    assert fixtures[2,1,20]['slots']['9']=='P226'
    for b in data:
        if 'slots' in b:
            assert all(0<=int(k)<27 for k in b['slots'])
        else:
            assert len(b['front']['lines'])==len(b['back']['lines'])==4
base='assets/minecraft/'
client=Path.home()/'.minecraft/versions/26.4.1/26.4.1.jar'
with zipfile.ZipFile(root/'dist/Gunz-Resources.zip') as rp,zipfile.ZipFile(client) as vanilla:
    files=set(rp.namelist())
    assert len([x for x in files if x.startswith(base+'blockstates/')])==7
    assert base+'textures/block/classblock/classblock.png' in files
    assert base+'models/block/classblock/assaultman.json' in files
    assert base+'textures/block/gunz/refrigerator.png' in files
    def require(path):
        assert path in files or path in vanilla.NameToInfo,path
    for f in files:
        if not f.startswith(base) or not f.endswith('.json'):continue
        doc=json.loads(rp.read(f))
        if '/blockstates/' in f:
            orig=json.loads(vanilla.read(f))
            assert set(doc.get('variants',{}))==set(orig.get('variants',{})),f
            for model in re.findall(r'"model"\s*:\s*"([^"]+)"',rp.read(f).decode()):
                require(base+'models/'+model.removeprefix('minecraft:')+'.json')
        if '/models/' in f:
            if 'parent' in doc:require(base+'models/'+doc['parent'].removeprefix('minecraft:')+'.json')
            textures=doc.get('textures',{})
            for tex in textures.values():
                if tex.startswith('#'):continue
                tex=tex.removeprefix('minecraft:')
                assert tex.startswith('block/'),(f,tex)
                require(base+'textures/'+tex+'.png')
            for element in doc.get('elements',[]):
                for face in element['faces'].values():
                    assert face['texture'].removeprefix('#') in textures,(f,face)
        if '/font/' in f:
            for provider in doc['providers']:
                assert base+'textures/'+provider['file'].removeprefix('minecraft:') in files
print('TDM signs, chests, original class models, block textures and fonts OK')
