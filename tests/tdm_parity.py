"""Check the packaged game against indexed original commands without running the original server."""
import csv,json,zipfile
from pathlib import Path
root=Path(__file__).resolve().parents[1]
data=root/'docs/original/data'
def rows(name):
    with (data/(name+'.tsv')).open() as f:
        return list(csv.reader(f,delimiter='\t'))[1:]
def entries(name):
    return [json.loads(s) for s in (data/(name+'.jsonl')).read_text().splitlines()]
commands=rows('functions')
blocks=rows('blocks')
assert len(commands)==426 and len({(f,n) for f,n,c in commands})==426
assert len({f for f,n,c in commands})==16
assert len(blocks)==len({tuple(r[:3]) for r in blocks})==567
assert all('command_block' in r[3] for r in blocks)
assert [r[-1].split(' @a')[0] for r in blocks if r[0]=='-1' and r[2]=='-32' and r[1] in ('1','2','3')]==['team join Red','team join Blue','team leave']
assert [r[-1].split()[-1] for r in blocks if r[0]=='-16' and r[2]=='-21' and 1<=int(r[1])<=6]==['15','15','30','10000','5','0']
with zipfile.ZipFile(root/'dist/plugins/Gunz.jar') as jar:
    def records(name):
        return {r[0]:r[1:] for r in csv.reader(jar.read(name).decode().splitlines())}
    maps=records('arenas.csv')
    scopes=records('scopes.csv')
    weapons=json.loads(jar.read('weapons.json'))
    items=rows('items')
    profiles=entries('weapons')
    assert len(profiles)==len(items)==43 and len(entries('projectiles'))==27
    assert [(a['source'],a['name']) for a in profiles]==[tuple(r[:2]) for r in items]
    assert {r[-1] for r in items if r[-1].startswith('tdm/')}=={k for k in weapons if k.startswith('tdm/')}
    assert sum(r[-1]=='미이식' for r in items)==10
    for r in items:
        key=r[-1]
        if not key.startswith('tdm/'):continue
        assert list(map(float,scopes[key]))==list(map(float,[r[12] or 1,r[13] or 0,r[10],r[11],r[3]])),key
        assert weapons[key]['source']=='weapons/'+Path(r[0]).name
    assert len(rows('maps'))==30 and len(maps)==28
    for i,*coords,status in rows('maps'):
        if i in ('15','25'):
            assert i not in maps and status=='제외'
            continue
        values=list(map(int,' '.join(coords).split()))
        if i in ('7','27'):
            for k in ([1,4] if i=='7' else [1,4,7,10]):values[k]+=1 if i=='7' else -1
            assert status=='좌표 보정'
        else:assert status=='일치'
        assert values==list(map(int,maps[i])),i
with zipfile.ZipFile(root/'dist/world/datapacks/Gunz.zip') as pack:
    names={'레드팀':'red','블루팀':'blue','무승부!':'draw','보스':'boss','헌터':'hunter'}
    checked=[]
    for mode in ('play_tdm','play_tdm_time','play_boss'):
        lines=[c.split('run title @a ')[1] for f,n,c in commands if f==mode and 'run title @a ' in c]
        expected=json.loads(next(c[9:] for c in lines if c.startswith('subtitle ')))
        for idx,key in [(1,'red'),(3,'blue')]:
            assert expected[idx].pop('score')['objective']==('TotalKill' if mode=='play_tdm_time' else 'Teamlife')
            expected[idx]['text']='$('+key+')'
        for c in lines:
            if not c.startswith('title '):continue
            name=names[json.loads(c[6:])[0]['text']]
            times,sub,title=pack.read('data/gunz/function/tdm/result/'+name+'.mcfunction').decode().splitlines()
            assert times=='title @s times 0 200 10' and times[9:] in lines
            assert sub.startswith('$title @s subtitle ') and json.loads(sub.split('subtitle ')[1])==expected
            assert title.startswith('title @s title ') and json.loads(title[15:])==json.loads(c[6:])
            checked.append(name)
    assert len(checked)==7 and set(checked)==set(names.values())
print('TDM original command index, 30 maps, weapon scopes and match titles OK')
