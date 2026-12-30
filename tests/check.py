import json, re, zipfile, itertools, math
from pathlib import Path
dist=Path(__file__).resolve().parents[1]/'dist'
with zipfile.ZipFile(dist/'plugins/Gunz.jar') as jar:
    assert jar.testzip() is None
    assert {'plugin.yml','kr/gunz/Gunz.class','kr/gunz/Rules.class'}<=set(jar.namelist())
with zipfile.ZipFile(dist/'world/datapacks/Gunz.zip') as dp,zipfile.ZipFile(dist/'Gunz-Resources.zip') as rp:
    for z in (dp,rp):
        assert z.testzip() is None
        for name in z.namelist():
            if name.endswith(('.json','.mcmeta')):json.loads(z.read(name))
    def fn(path):return dp.read('data/gunz/function/'+path+'.mcfunction').decode()
    for mode in ['tdm','br']:
        assert 'function gunz:'+mode+'/kit' in fn(mode+'/start')
        assert fn(mode+'/second')
        item=re.search('item_model="gunz:([^"]+)"',fn(mode+'/kit'))[1]
        model=json.loads(rp.read(f'assets/gunz/items/{item}.json'))['model']['model'].split(':')[1]
        data=json.loads(rp.read(f'assets/gunz/models/{model}.json'))
        for e in data['elements']:
            for f in e['faces'].values():
                ref=data['textures'][f['texture'][1:]].split(':')[1]
                assert rp.read(f'assets/gunz/textures/{ref}.png')[:4]==b'\x89PNG'
    for f in dp.namelist():
        if f.endswith('.mcfunction'):
            for target in re.findall(r'function gunz:([a-z0-9_/]+)',dp.read(f).decode()):
                assert fn(target)
    assert fn('end')
    blocks=set()
    for line in fn('arena').splitlines():
        if line.startswith('#'):continue
        cmd,*coords,block,mode=line.split()[:9]
        assert cmd=='fill' and mode in ('keep','replace')
        x,y,z,X,Y,Z=map(int,coords)
        assert -33<=x<=X<=33 and -33<=z<=Z<=33 and 219<=y<=Y<=224
        blocks.update(itertools.product(range(x,X+1),range(y,Y+1),range(z,Z+1)))
    for n in range(2,17):
        for i in range(n):
            a=2*math.pi*i/n
            x,z=[math.floor(0.5+21*f(a)) for f in (math.cos,math.sin)]
            assert (x,219,z) in blocks and (x,220,z) not in blocks
print('JAR, functions, model dependencies, arena spawns OK')

import gzip,struct,io
with zipfile.ZipFile(dist/'plugins/Gunz.jar') as jar:
    for mode in ('br','tdm'):
        raw=io.BytesIO(gzip.decompress(jar.read(f'maps/{mode}.gz')))
        w,h,d,count=struct.unpack('>4H',raw.read(8))
        palette=[raw.readline().decode().strip().split('[')[0] for _ in range(count)]
        assert not any('command_block' in name for name in palette)
        cells=struct.unpack('>'+str(w*h*d)+'H',raw.read())
        assert max(cells)<count and palette[0]=='air'
        def at(x,y,z):
            assert 0<=x<w and 0<=y<h and 0<=z<d
            return palette[cells[(y*d+z)*w+x]]
        if mode=='tdm':
            for x,y,z in [(12,8,28),(116,6,63)]:
                assert [at(x,y+i,z) for i in [-1,0,1]]==['smooth_stone','air','air']
        else:
            assert at(36,5,36)=='gold_block'
            for z in [28,36,44]:
                assert at(36,6,z)==at(36,7,z)=='air'
            for i in range(16):
                a=2*math.pi*i/16
                def pad(r):
                    x,z=[math.floor(36.5+r*f(a)) for f in (math.cos,math.sin)]
                    for y in range(30,0,-1):
                        if at(x,y-1,z) in ('stone','smooth_stone','gray_concrete','grass_block','cyan_terracotta','white_terracotta','dead_brain_coral_block') and at(x,y,z)==at(x,y+1,z)=='air':
                            return True
                assert any(pad(r) for r in range(17,26)),i
with zipfile.ZipFile(dist/'world/datapacks/Gunz.zip') as dp,zipfile.ZipFile(dist/'Gunz-Resources.zip') as rp:
    refs=set()
    for path in dp.namelist():
        if path.endswith('.mcfunction'):
            refs.update(re.findall(r'item_model="gunz:([^"]+)"',dp.read(path).decode()))
    assert len(refs)==42
    for item in refs:
        model=json.loads(rp.read(f'assets/gunz/items/{item}.json'))['model']['model'].split(':')[1]
        data=json.loads(rp.read(f'assets/gunz/models/{model}.json'))
        for e in data['elements']:
            for face in e['faces'].values():
                key=data['textures'][face['texture'][1:]].split(':')[1]
                assert 'assets/gunz/textures/'+key+'.png' in rp.namelist()
print('42 equipment models, 2 map volumes, 16 BR and both TDM spawns OK')
with zipfile.ZipFile(dist/'Gunz-Resources.zip') as rp:
    names=set(rp.namelist())
    assert len(names)==len(rp.namelist())
    models=[n for n in names if n.startswith('assets/gunz/models/item/') and n.endswith('.json')]
    assert len(models)==249
    for model in models:
        data=json.loads(rp.read(model))
        assert 'particle' in data['textures']
        for element in data['elements']:
            for face in element['faces'].values():
                key=data['textures'][face['texture'].removeprefix('#')].split(':')[1]
                assert 'assets/gunz/textures/'+key+'.png' in names,(model,key)
    for s in json.loads(rp.read('assets/gunz/sounds.json')).values():
        for path in s['sounds']:
            assert rp.read('assets/gunz/sounds/'+path.split(':')[1]+'.ogg').startswith(b'OggS')
    with zipfile.ZipFile(dist/'plugins/Gunz.jar') as jar:
        stats=json.loads(jar.read('weapons.json'))
        assert len(stats)==99
        assert {row.split(',')[0] for row in jar.read('scopes.csv').decode().splitlines()}==set(stats)
        events=json.loads(rp.read('assets/gunz/sounds.json'))
        for action,config in json.loads(jar.read('actions.json')).items():
            assert f'assets/gunz/items/tdm/{action}.json' in names
            for group in ('impact','fire','bounce'):
                for cue in config[group]:
                    key=cue['key']
                    assert key.startswith('minecraft:') or key.removeprefix('gunz:') in events
        for weapon,spec in stats.items():
            for kind in ['acquire','fire','cycle','load','finish','aim','unAim','impact']:
                for cue in spec[kind]:
                    key=cue['key']
                    assert key.startswith('minecraft:') or key.removeprefix('gunz:') in events,(weapon,key)
                    assert cue['delay']>=0 and cue['volume']>=0
            if spec['radius']:assert spec['impact'],weapon
        assert len([f for f in names if f.endswith('.ogg')])==106
        assert all(json.loads(rp.read(f))['hand_animation_on_swap']==False for f in names if f.startswith('assets/gunz/items/'))
print('249 models, 99 profiles and 106 sound clips OK')

# Check the actual deployed model references against the first-person hand offset.
with zipfile.ZipFile(dist/'plugins/Gunz.jar') as jar,zipfile.ZipFile(dist/'Gunz-Resources.zip') as rp:
    profiles={row.split(',')[0]:float(row.split(',')[1]) for row in jar.read('scopes.csv').decode().splitlines()}
    assert sum(n.startswith('assets/gunz/items/tdm/') and n.endswith('_aim.json') for n in rp.namelist())==58
    scoped={k for k,v in profiles.items() if v>1}
    assert len(scoped)==92 and scoped=={k for k,v in stats.items() if v['aimModel']}
    assert sum(v['aimModel'].startswith('br/') for v in stats.values())==20
    for key in scoped:
        aim=stats[key]['aimModel']
        if '/' not in aim:aim='tdm/'+aim
        ref=json.loads(rp.read(f'assets/gunz/items/{aim}.json'))['model']['model']
        display=json.loads(rp.read('assets/gunz/models/'+ref.split(':')[1]+'.json'))['display']
        pose=display['firstperson_righthand']
        assert display['firstperson_lefthand']==pose
        # Sidewinder's sight post is mounted on the left of the launcher.
        x=5.875 if aim=='tdm/sidewinder_aim' else 8
        dx=.56*16+pose['translation'][0]+(x-8)*pose.get('scale',[1])[0]
        assert abs(dx)<.03 and abs(pose['rotation'][1])<.2,(key,dx)
        if aim in ('tdm/hk416_aim','tdm/m200_aim'):
            h={'tdm/hk416_aim':9.125,'tdm/m200_aim':9.6625}[aim]
            assert abs(-.52*16+pose['translation'][1]+(h-8)*pose['scale'][1])<.01
print('58 TDM sights and 92 scoped loadouts aligned in model space')
