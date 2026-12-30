"""Extract display-only TDM signs, chest slots and the original block pack."""
import json,re,shutil,zlib
from pathlib import Path
from terrain import Reader

root=Path(__file__).resolve().parents[1]
original=root.parent/'Asset/TDM'
server=original/'TDM-master'
assets=original/'TDM_41A/assets/minecraft'
out=root/'inputs/tdm_environment/assets/minecraft'

def write(path,data):
    path.parent.mkdir(parents=True,exist_ok=True)
    path.write_text(json.dumps(data,ensure_ascii=False,separators=(',',':'))+'\n')

def copy(src,dest):
    dest.parent.mkdir(parents=True,exist_ok=True)
    shutil.copyfile(src,dest)

def pack():
    for directory in ('blockstates','textures/block','textures/font','font'):
        for f in sorted((assets/directory).rglob('*')):
            if f.is_file() and f.suffix in ('.png','.mcmeta','.json'):
                dest=out/f.relative_to(assets)
                if f.suffix=='.png':copy(f,dest)
                else:write(dest,json.loads(f.read_text()))
    nest=out/'blockstates/bee_nest.json'
    nest.write_text(nest.read_text().replace('"minecraft:block/bee_nest"', '"minecraft:block/bee_nest_empty"'))
    models=set((assets/'models/block').rglob('*.json'))
    # Unused original model with no corresponding texture.
    models.discard(assets/'models/block/classblock/john_wick.json')
    for f in (assets/'blockstates').glob('*.json'):
        for name in re.findall(r'"model"\s*:\s*"minecraft:(item/[^"]+)"',f.read_text()):
            models.add(assets/'models'/f'{name}.json')
    done=set()
    while models:
        f=models.pop()
        if f in done:continue
        done.add(f)
        data=json.loads(f.read_text())
        parent=data.get('parent','').removeprefix('minecraft:')
        if parent.startswith('item/'):models.add(assets/'models'/f'{parent}.json')
        textures=data.get('textures',{})
        for name,value in textures.items():
            tex=value.removeprefix('minecraft:')
            if tex.startswith('item/'):
                target='block/gunz/'+tex[5:]
                # The identical BR refrigerator model still has its missing diffuse map.
                src=assets/f'textures/{tex}.png'
                if tex=='item/refrigerator' and not src.exists():
                    src=original/'BR_5B/assets/minecraft/textures/item/refrigerator.png'
                copy(src,out/f'textures/{target}.png')
                textures[name]=target
        if f.name=='pointed_dripstone.json':
            textures['cross']='block/packed_ice'
        if textures and 'particle' not in textures:
            textures['particle']=next(iter(textures.values()))
        write(out/f.relative_to(assets),data)

def entities():
    for f in sorted((server/'playzone/region').glob('r.*.mca')):
        data=f.read_bytes()
        for i in range(0,4096,4):
            off=int.from_bytes(data[i:i+3],'big')*4096
            if not off:continue
            n=int.from_bytes(data[off:off+4],'big')
            assert data[off+4]==2
            raw=zlib.decompress(data[off+5:off+4+n])
            if b':sign' not in raw and b':chest' not in raw and b':hanging_sign' not in raw:continue
            match=re.search(rb'\x09(?:\x00\x0cTileEntities|\x00\x0eblock_entities)\x0a',raw)
            if match:
                reader=Reader(raw)
                reader.pos=match.end()-1
                yield from reader.get(9)

def display(obj):
    if isinstance(obj,str):return {'text':obj}
    line={k:v for k,v in obj.items() if k in ('text','color','bold','italic','strikethrough','underlined','obfuscated')}
    if 'extra' in obj:line['extra']=[display(x) for x in obj['extra']]
    return line

def side(obj):
    return dict(color=obj['color'],glow=bool(obj['has_glowing_text']),
                lines=[display(json.loads(t)) for t in obj['messages']])

def chest(b):
    path=server/'plugins/TreasureChest/treasure/playzone'/('{x}_{y}_{z}.yml'.format(**b))
    slots={}
    if path.exists():
        for item in path.read_text().split('      item')[1:]:
            title=re.search(r'"weaponmechanics:weapon-title": "([^"]+)"',item)
            if title:slots[int(item.split(':')[0])]=title[1]
    else:
        for item in b.get('Items',[]):
            name=item.get('tag',{}).get('PublicBukkitValues',{}).get('weaponmechanics:weapon-title')
            if name:slots[item['Slot']]=name
    return slots

def fixtures():
    rows=[]
    for b in entities():
        row={k:b[k] for k in ('x','y','z')}
        if b['id'] in ('minecraft:sign','minecraft:hanging_sign'):
            row.update(front=side(b['front_text']),back=side(b['back_text']))
            if all(line=={'text':''} for which in ('front','back') for line in row[which]['lines']):continue
        elif b['id']=='minecraft:chest':row['slots']=chest(b)
        else:continue
        rows.append(row)
    rows.sort(key=lambda r:(r['x'],r['y'],r['z']))
    target=root/'src/main/resources/tdm-fixtures.json'
    target.write_text('[\n'+',\n'.join(json.dumps(r,ensure_ascii=False,separators=(',',':')) for r in rows)+'\n]\n')
    print(sum('front' in r for r in rows),'signs,',sum('slots' in r for r in rows),'chests')

if __name__=='__main__':
    pack()
    fixtures()
