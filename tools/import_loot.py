"""Extract only the original BR weapon chest locations and supported weapon IDs."""
from pathlib import Path
from collections import Counter
import json,re,sys
from terrain import block
root=Path(__file__).resolve().parents[1]
base=(Path(sys.argv[1]) if len(sys.argv)>1 else root.parent/'Asset/TDM')/'BR-main/plugins/TreasureChest'
regions=root/'test-server/gunz_flat/dimensions/gunz/br/region'
materials=json.loads((root/'inputs/br_materials.json').read_text())
pools={}
counts=Counter()
for group in sorted((base/'groups').glob('w[123][12].yml')):
    text=group.read_text()
    coords=re.findall(r'x: (-?\d+)\.0\s+y: (-?\d+)\.0\s+z: (-?\d+)\.0',text)
    for pos in coords:
        loc=tuple(map(int,pos))
        chest=base/'treasure/playzone'/('_'.join(pos)+'.yml')
        data=chest.read_text()
        actual=block(regions,*loc).split('[')[0]
        counts[actual]+=1
        if actual not in ('chest','trapped_chest','barrel'): continue
        guns=[materials[k.lower()] for k in re.findall('^          type: (\\w+)',data,re.M) if k.lower() in materials]
        if guns:pools[loc]=guns
print(counts,len(pools),len(set(g for pool in pools.values() for g in pool)))
with (root/'src/main/resources/loot.csv').open('w') as out:
    for loc,pool in sorted(pools.items()):print(*loc,*pool,sep=',',file=out)
