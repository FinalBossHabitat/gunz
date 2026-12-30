"""Restore missing Paper 26.4.1 settings only from this save's own default dimensions."""
from pathlib import Path
import gzip
import sys

REL = Path("data/minecraft/world_gen_settings.dat")

def read_settings(world):
    default = world / "dimensions/minecraft"
    sources = [default / key / REL for key in ("overworld", "the_nether", "the_end")]
    payload = sources[0].read_bytes()
    decoded = gzip.decompress(payload)
    if not all(k in decoded for k in (b'DataVersion', b'dimensions', b'minecraft:overworld', b'seed')):
        raise ValueError("Unexpected world settings format")
    if not all(gzip.decompress(p.read_bytes()) == decoded for p in sources[1:]):
        raise ValueError("Default world settings differ. Review the save before importing.")
    return payload

def seed(path, payload):
    target = path / REL
    if target.exists():
        return False
    target.parent.mkdir(parents=True,exist_ok=True)
    with target.open("xb") as f:
        f.write(payload)
    assert target.read_bytes()==payload
    return True

def repair(world):
    for key in ("br", "tdm", "lobby"):
        folder = world / "dimensions/gunz" / key
        if folder.is_dir() and not (folder/REL).exists():
            if seed(folder,read_settings(world)):
                print("Restored",folder/REL)

if __name__=="__main__":
    repair(Path(sys.argv[1]))
