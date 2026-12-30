"""Index the TDM sources only. Works offline. No profiles, databases or credentials."""
from pathlib import Path
import argparse,csv,io,json,os,re,subprocess,zlib
from terrain import Reader,block

root=Path(__file__).resolve().parents[1]
server=root.parent/'Asset/TDM/TDM-master'
region=server/'playzone/region'
functions=server/'playzone/datapacks/Gunzdatapack/data/gunz/functions'
wm=server/'plugins/WeaponMechanics'
output=root/'docs/original/data'

def render(obj):
    return json.dumps(obj,ensure_ascii=False,separators=(',',':'))

def table(rows):
    out=io.StringIO()
    csv.writer(out,delimiter='\t',lineterminator='\n').writerows(rows)
    return out.getvalue()

def load_functions():
    result={}
    for path in sorted(functions.glob('*.mcfunction')):
        result[path.stem]=[(i,line.strip()) for i,line in enumerate(path.read_text().splitlines(),1)
                           if line.strip() and not line.lstrip().startswith('#')]
    return result

def command_blocks():
    for path in sorted(region.glob('r.*.mca')):
        data=path.read_bytes()
        for i in range(0,4096,4):
            off=int.from_bytes(data[i:i+3],'big')*4096
            if not off:continue
            size=int.from_bytes(data[off:off+4],'big')
            assert data[off+4]==2
            raw=zlib.decompress(data[off+5:off+4+size])
            if b'Command' not in raw:continue
            reader=Reader(raw)
            reader.number(1);reader.get(8)
            doc=reader.get(10);doc=doc.get('Level',doc)
            for ent in doc.get('block_entities',doc.get('TileEntities',[])):
                cmd=ent.get('Command','').strip()
                if not cmd:continue
                x,y,z=(ent[k] for k in 'xyz')
                # Store conditions and block state, never LastOutput, player names from logs or server configs.
                if re.search('https?://|webhook|token',cmd,re.I):
                    cmd='[external reference omitted]'
                yield x,y,z,block(region,x,y,z),ent.get('auto',0),ent.get('powered',0),cmd.replace('\n',' ')

def yaml_data():
    cp=os.pathsep.join(str(f) for dep in ('snakeyaml','gson')
        for f in (root/'test-server/libraries').rglob(dep+'-*.jar'))
    folders=[wm/'weapons',wm/'projectiles']
    data=json.loads(subprocess.check_output([root/'test-server/.java25/bin/java','-cp',cp,
        root/'tools/ReadWeapons.java',*folders]))
    paths=sorted(f for d in folders for f in d.rglob('*.yml'))
    assert len(paths)==len(data),'duplicate YAML file names'
    return {str(f.relative_to(wm)):data[f.relative_to(wm).parts[0]+'/'+f.name] for f in paths}

def items(data):
    yield ('원본 경로','이름','발사체','발사 간격(틱)','발사체 수','속도','직격','폭발','반경','신관(틱)','탄창','장전(틱)','조준 배율','조준 후 대기(틱)','반동 밀기(ms)','복귀(ms)','Gunz 대응')
    stats=json.loads((root/'src/main/resources/weapons.json').read_text())
    current={s['source']:k for k,s in stats.items() if k.startswith('tdm/')}
    for f,group in data.items():
        if not f.startswith('weapons/'):continue
        for name,c in group.items():
            a=c['Shoot'];b=c.get('Damage',{});e=c.get('Explosion',{});r=c.get('Reload',{})
            scope=c.get('Scope',{});recoil=a.get('Recoil',{})
            id=current.get('weapons/'+Path(f).name,{'Baton':'V','Grenade2':'G'}.get(name,'미이식'))
            yield (f,name,c.get('Projectile'),a.get('Delay_Between_Shots'),a.get('Projectiles_Per_Shot'),
                a.get('Projectile_Speed'),b.get('Base_Damage'),b.get('Base_Explosion_Damage'),
                e.get('Explosion_Type_Data',{}).get('Radius'),e.get('Detonation',{}).get('Delay_After_Impact'),
                r.get('Magazine_Size'),r.get('Reload_Duration'),scope.get('Zoom_Amount'),
                scope.get('Shoot_Delay_After_Scope'),recoil.get('Push_Time'),recoil.get('Recover_Time'),id)

def maps(func):
    teams=[]
    for side in ('red','blue'):
        rows={}
        for _,cmd in func['battle_'+side]:
            if 'Map=' in cmd:
                ident,*values=map(int,re.findall(r'-?\d+',cmd.split('Map=')[1]))
                assert len(values)==6 and ident not in rows
                rows[ident]=values
        teams.append(rows)
    assert set(teams[0])==set(teams[1])==set(range(1,31))
    yield ('번호','Red 위치','Red 시선','Blue 위치','Blue 시선','현재 적용')
    live={int(r[0]):list(map(int,r[1:])) for r in csv.reader((root/'src/main/resources/arenas.csv').read_text().splitlines())}
    for i in sorted(teams[0]):
        points=teams[0][i]+teams[1][i]
        yield (i,*(' '.join(map(str,points[j:j+3])) for j in range(0,12,3)),
            '제외' if i not in live else '일치' if live[i]==points else '좌표 보정')

def results(func):
    for mode,labels in [('play_tdm_time',{'블루팀':'blue','레드팀':'red','무승부!':'draw'}),
                        ('play_boss',{'헌터':'hunter','보스':'boss'})]:
        lines=[cmd.split('run title @a ')[1] for _,cmd in func[mode] if 'run title @a ' in cmd]
        times=next(line for line in lines if line.startswith('times '))
        subtitle=json.loads(next(line[9:] for line in lines if line.startswith('subtitle ')))
        for pos,key in [(1,'red'),(3,'blue')]:
            del subtitle[pos]['score']
            subtitle[pos]['text']='$('+key+')'
        for line in lines:
            if not line.startswith('title '):continue
            title=json.loads(line[6:])
            name=labels[title[0]['text']]
            yield root/f'datapack/data/gunz/function/tdm/result/{name}.mcfunction',(
                'title @s '+times+'\n$title @s subtitle '+render(subtitle)+'\ntitle @s title '+render(title)+'\n')

def generate():
    func=load_functions()
    yield output/'functions.tsv',table([('함수','행','원본 명령')]+[(name,i,cmd) for name,lines in func.items() for i,cmd in lines])
    yield output/'maps.tsv',table(maps(func))
    yield from results(func)
    yield output/'blocks.tsv',table([('X','Y','Z','블록 및 방향','자동','저장 전원','원본 명령')]+sorted(command_blocks()))
    data=yaml_data()
    yield output/'items.tsv',table(items(data))
    # Keep exact nested conditions and timings without copying cosmetics or weapon artwork.
    for part in ('weapons','projectiles'):
        rows=[]
        for f,group in data.items():
            if not f.startswith(part+'/'):continue
            for name,c in group.items():
                rules={k:v for k,v in c.items() if k not in ('Info','Cosmetics','Show_Time','Trail')}
                if 'Info' in c:
                    rules['Info']={k:v for k,v in c['Info'].items() if k in ('Weapon_Equip_Delay','Cancel')}
                rows.append(render(dict(source=f,name=name,rules=rules)))
        yield output/(part+'.jsonl'),'\n'.join(rows)+'\n'

if __name__=='__main__':
    parser=argparse.ArgumentParser()
    parser.add_argument('--check',action='store_true')
    args=parser.parse_args()
    different=[]
    for path,text in generate():
        if args.check:
            if not path.exists() or path.read_text()!=text:different.append(path.name)
        else:
            path.parent.mkdir(parents=True,exist_ok=True)
            path.write_text(text)
        print(path.name,len(text.splitlines()))
    if different:raise SystemExit('TDM source drift: '+', '.join(different))
