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

# Original TDM selection, quick return and deployment gates, including boss rooms.
region=world/'tdm/region'
for sign in (-1,1):
    for start in (2,22):
        for lane in range(start,start+16,2):
            x=sign*lane
            for z in (18,23):
                assert block(region,x,2,z).startswith('polished_blackstone_pressure_plate'),(x,z)
                assert block(region,x,3,z)=='air',(x,z)
            entrance='bedrock' if x in (-30,-28,-26,-24) else 'air'
            assert block(region,x,1,25)==block(region,x,2,25)==entrance,x
    for x,z in [(8,50),(9,34),(29,50),(29,34)]:
        assert block(region,x*sign,2,z)==block(region,x*sign,3,z)=='air',(x*sign,z)
for x in (-29,-12,-4,4,12,25,33):
    assert block(region,x,1,39).startswith('stone_pressure_plate'),x
print('TDM team rooms, 32 class lanes and 7 respawn gates OK')
