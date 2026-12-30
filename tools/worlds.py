"""Transfer old Anvil terrain to new, previously unused Gunz dimensions."""
import re,struct,zlib,sys,os,tempfile,shutil
from pathlib import Path
from concurrent.futures import ThreadPoolExecutor
from terrain import Reader
from world_settings import read_settings, seed
LIST=re.compile(b'\x09(?:\x00\x0cTileEntities|\x00\x0eblock_entities|\x00\x08Entities)\x0a')
COMMAND=re.compile(b'\x08\x00\x04Name..minecraft:(?:repeating_|chain_)?command_block',re.S)
def clean(raw):
    edits=[]
    for m in LIST.finditer(raw):
        stream=Reader(raw)
        stream.pos=m.end()-1
        entities=stream.get(9)
        if entities:edits.append((m.end(),stream.pos))
    for start,end in reversed(edits):
        raw=raw[:start]+bytes(4)+raw[end:]
    raw=COMMAND.sub(b'\x08\x00\x04Name\x00\x0fminecraft:stone',raw)
    if b'minecraft:command_block' in raw or COMMAND.search(raw): raise ValueError('Unremoved command data')
    return raw

def convert(pair):
    src,dst=pair
    data=src.read_bytes()
    output=bytearray(data[:8192])
    n=0
    for i in range(0,4096,4):
        off=int.from_bytes(data[i:i+3],'big')*4096
        if not off:continue
        size=int.from_bytes(data[off:off+4],'big')
        assert data[off+4]==2
        compressed=data[off+5:off+4+size]
        raw=zlib.decompress(compressed)
        fixed=clean(raw)
        if fixed!=raw:compressed=zlib.compress(fixed,4)
        length=len(compressed)+1
        sectors=(length+4+4095)//4096
        output[i:i+4]=(len(output)//4096).to_bytes(3,'big')+bytes([sectors])
        output.extend(struct.pack('>IB',length,2)+compressed)
        output.extend(bytes(-len(output)%4096))
        n+=1
    dst.write_bytes(output)
    return n

if __name__=='__main__':
    base=Path(sys.argv[1])
    dest=Path(sys.argv[2])/'dimensions/gunz'
    if dest.exists():sys.exit('Existing dimension directory, refusing to overwrite')
    try:
        payload=read_settings(Path(sys.argv[2]))
    except FileNotFoundError:
        sys.exit('Initialize the flat world without Gunz.jar and Gunz.zip, then stop Paper before importing. See README.md.')
    with tempfile.TemporaryDirectory(dir=dest.parent) as tmp, ThreadPoolExecutor(4) as pool:
        target=Path(tmp)/'gunz'
        for mode,server in [('tdm','TDM-master'),('br','BR-main')]:
            folder=target/mode/'region'
            folder.mkdir(parents=True)
            seed(folder.parent,payload)
            files=sorted((base/server/'playzone/region').glob('*.mca'))
            assert files
            count=sum(pool.map(convert,[(f,folder/f.name) for f in files]))
            print(mode,len(files),count,flush=True)
        target.rename(dest)
