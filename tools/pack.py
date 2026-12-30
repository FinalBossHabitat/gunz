"""Package the actual match equipment. Avoid vanilla item overrides."""
import json, re, sys, zipfile
from pathlib import Path
from poses import first_person
root=Path(__file__).resolve().parents[1]
source=Path(sys.argv[1]).resolve() if len(sys.argv)>1 else root/'inputs'
dist=root/'dist'
(dist/'world/datapacks').mkdir(exist_ok=True,parents=True)
def dump(data):
    return json.dumps(data,ensure_ascii=False,separators=(',',':'))
with zipfile.ZipFile(dist/'world/datapacks/Gunz.zip','w',zipfile.ZIP_DEFLATED) as z:
    for f in sorted((root/'datapack').rglob('*')):
        if f.is_file(): z.write(f,f.relative_to(root/'datapack'))
with zipfile.ZipFile(dist/'Gunz-Resources.zip','w',zipfile.ZIP_DEFLATED) as z:
    z.writestr('pack.mcmeta',dump({'pack':{'description':'Gunz • TDM + BR','min_format':[104,0],'max_format':[104,0]}}))
    environment=source/'tdm_environment'
    for f in sorted(environment.rglob('*')):
        if f.is_file(): z.write(f,f.relative_to(environment))
    events=json.loads((root/'inputs/events.json').read_text())
    for dest,path in events['audio'].items():
        z.write(source/path,f'assets/gunz/sounds/{dest}.ogg')
    z.writestr('assets/gunz/sounds.json',dump(events['sounds']))
    for ns,folder,name,original in json.loads((root/'inputs/models.json').read_text()):
        assets=source/folder/'assets/minecraft'
        model=json.loads((assets/f'models/item/{original}.json').read_text())
        model.pop('groups',None)
        for k,v in model['textures'].items():
            v=v.removeprefix('minecraft:')
            new=f'item/{ns}/'+v.removeprefix('item/').lower()
            target=f'assets/gunz/textures/{new}.png'
            if target not in z.namelist():
                z.write(assets/f'textures/{v}.png',target)
                meta=assets/f'textures/{v}.png.mcmeta'
                if meta.exists():z.write(meta,target+'.mcmeta')
            model["textures"][k]="gunz:"+new
        # Some original railgun and bow faces have an unbound #missing slot.
        if any(f['texture']=='#missing' for e in model['elements'] for f in e['faces'].values()):
            model['textures']['missing']=model['textures'].get('particle',next(iter(model['textures'].values())))
        model['textures'].setdefault('particle',next(iter(model['textures'].values())))
        first_person(ns,name,model)
        item=f'{ns}/{name}'
        z.writestr(f'assets/gunz/models/item/{item}.json',dump(model))
        z.writestr(f'assets/gunz/items/{item}.json',dump({'hand_animation_on_swap':False,'model':{'type':'minecraft:model','model':'gunz:item/'+item}}))
print('Packaged',dist)
