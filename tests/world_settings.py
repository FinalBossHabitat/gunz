from pathlib import Path
import sys,tempfile,gzip
base=Path(__file__).resolve().parents[1]
sys.path.insert(0,str(base/'tools'))
from world_settings import REL,read_settings,repair
src=read_settings(base/'test-server/gunz_flat')
with tempfile.TemporaryDirectory() as tmp:
    world=Path(tmp)
    for key in ('minecraft/overworld','minecraft/the_nether','minecraft/the_end','gunz/br','gunz/tdm'):
        folder=world/'dimensions'/key
        (folder/REL).parent.mkdir(parents=True)
        if key.startswith('minecraft'): (folder/REL).write_bytes(src)
    dim=world/'dimensions/gunz'
    (dim/'br'/REL).write_bytes(b'preserve')
    repair(world)
    repair(world)
    assert (dim/'br'/REL).read_bytes()==b'preserve'
    assert (dim/'tdm'/REL).read_bytes()==src
    assert not (dim/'lobby').exists()
    (world/'dimensions/minecraft/the_end'/REL).write_bytes(gzip.compress(b'different'))
    try:read_settings(world)
    except ValueError:pass
    else:raise AssertionError('mismatched settings accepted')
print('World settings OK')
