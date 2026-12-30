from terrain import block
from pathlib import Path
import sys,re
root=Path(__file__).resolve().parents[1]
regions=root/'test-server/gunz_flat/dimensions/gunz'
source=Path(sys.argv[1])/'playzone/datapacks/Gunzdatapack/data/gunz/functions'
def read(side):
    f=(source/f'battle_{side}.mcfunction').read_text()
    return [list(map(int,s)) for s in re.findall(r'Map=(\d+).*?tp @s (.*?) (.*?) (.*?) facing (.*?) (.*?) (.*)',f)]

def valid(folder,x,y,z):
    if any(block(folder,x,y+i,z)!='air' for i in [0,1]):return False
    floor=block(folder,x,y-1,z).split('[')[0]
    return not any(k in floor for k in ['air','water','carpet','grass_path','lava','wall','fence','wire','leaves','button','ladder','barrier','rail','pane','door','fire','vine','lantern','chain','torch','sign','flower','banner','trap','snow','cactus','web','cane','bars']) and floor not in ['grass','tall_grass']
def near(folder,x,y,z):
    for r in range(21):
        for i in range(-r,r+1):
            for j in range(-r,r+1):
                if max(abs(i),abs(j))!=r:continue
                for dy in (0,1,-1,2,-2,3,-3,-4,-5,4,5,6,-6,7,-7,8,-8):
                    if valid(folder,x+i,y+dy,z+j):return x+i,y+dy,z+j
    raise ValueError((x,y,z))
def tdm(a):
    i,x,y,z,u,v,w=a
    xyz=near(regions/'tdm/region',x,y,z)
    if xyz!=(x,y,z):print(i,(x,y,z),xyz)
    return [*xyz,xyz[0]+u-x,xyz[1]+v-y,xyz[2]+w-z]
teams=[]
for a,b in zip(read('red'),read('blue')):
    assert a[0]==b[0]
    if a[0] in (15,25):continue
    teams.append([a[0],*tdm(a),*tdm(b)])
assert len(teams)==28
def br(x,z):
    folder=regions/'br/region'
    for r in range(16):
        for i in range(-r,r+1):
            for j in range(-r,r+1):
                if max(abs(i),abs(j))!=r:continue
                for y in range(156,8,-1):
                    if block(folder,x+i,y-1,z+j)=='air':continue
                    if valid(folder,x+i,y,z+j):return [x+i,y,z+j]
                    break
    raise ValueError((x,z))
points=[br(x,z) for x,z in [(25,-275),(-500,-250),(225,300),(-450,250),(150,-500),(-100,100),(125,-125),(-150,-150),(50,-50),(120,-285),(-180,50),(200,-440),(-390,205),(201,260),(-96,-150),(5,-98),(-25,-261)]]
print(points)
for name,rows in [('arenas',teams),('br',points)]:
    with (root/f'src/main/resources/{name}.csv').open('w') as fp:
        for row in rows:print(*row,sep=',',file=fp)
