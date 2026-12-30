from pathlib import Path
import sys,zipfile,math
root=Path(__file__).resolve().parents[1]
sys.path.insert(0,str(root/'tools'))
from terrain import block
world=root/'test-server/gunz_flat/dimensions/gunz'
res=root/'src/main/resources'
def check(mode,row):
    x,y,z=row[:3]
    area=world/mode/'region'
    assert block(area,x,y,z)==block(area,x,y+1,z)=='air',row
    assert block(area,x,y-1,z) not in ('air','water','lava'),row
    return block(area,x,y-1,z)
rows=[list(map(int,line.split(','))) for line in (res/'arenas.csv').read_text().splitlines()]
assert len(rows)==28 and len(set(row[0] for row in rows))==28
for a in rows:
    check('tdm',a[1:]);check('tdm',a[7:])
    assert math.dist(a[1:4],a[7:10])>6
points=[list(map(int,line.split(','))) for line in (res/'br.csv').read_text().splitlines()]
assert len(points)==17
for x,y,z in points:
    check('br',[x,y,z])
    assert math.hypot(x-25,z+275)<800
print('28 TDM pairs, BR center and 16 spawns OK')
with zipfile.ZipFile(root/'dist/world/datapacks/Gunz.zip') as dp:
    for dim in ['tdm','br','lobby']:
        assert dp.read('data/gunz/dimension/'+dim+'.json')
print('3 dimensions OK')
chests=set()
weapons=set()
for line in (res/'loot.csv').read_text().splitlines():
    x,y,z,*pool=line.split(',')
    xyz=tuple(map(int,(x,y,z)))
    assert xyz not in chests and pool and all(k.startswith('br/') for k in pool)
    assert block(world/'br/region',*xyz).split('[')[0]=='chest',xyz
    chests.add(xyz)
    weapons.update(pool)
assert len(chests)==384 and len(weapons)==33
print('384 BR weapon chests verified on disk, 33 weapon IDs')
