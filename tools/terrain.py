"""Extract geometry only, without entities, commands, inventories or level data."""
import gzip, struct, zlib, sys, itertools, math
from collections import Counter
from pathlib import Path
from functools import lru_cache

class Reader:
    def __init__(self,data):
        self.data=data
        self.pos=0
    def take(self,n):
        i=self.pos
        self.pos+=n
        return self.data[i:i+n]
    def number(self,n):
        return int.from_bytes(self.take(n),'big',signed=True)
    def get(self,t):
        if 1<=t<=6:
            return self.number([0,1,2,4,8,4,8][t])
        if t==8:
            return self.take(self.number(2)).decode('utf8','replace')
        if t in (7,11,12):
            n=self.number(4)
            data=self.take(n*{7:1,11:4,12:8}[t])
            return struct.unpack('>'+str(n)+'Q',data) if t==12 else data
        if t==9:
            child=self.number(1)
            return [self.get(child) for _ in range(self.number(4))]
        if t==10:
            d={}
            while (child:=self.number(1)):
                name=self.get(8)
                d[name]=self.get(child)
            return d
        raise ValueError(t)

@lru_cache(256)
def chunk(folder,x,z):
    with (folder/f'r.{x//32}.{z//32}.mca').open('rb') as fp:
        fp.seek(4*(x%32+32*(z%32)))
        offset=int.from_bytes(fp.read(3),'big')
        assert offset,(x,z)
        fp.seek(offset*4096)
        size=int.from_bytes(fp.read(4),'big')
        assert fp.read(1)==b'\x02'
        stream=Reader(zlib.decompress(fp.read(size-1)))
    assert stream.number(1)==10
    stream.get(8)
    doc=stream.get(10)
    root=doc.get('Level',doc)
    assert (root['xPos'],root['zPos'])==(x,z)
    result={}
    for s in root.get('sections',root.get('Sections',[])):
        states=s.get('block_states',s)
        palette=states.get('palette',states.get('Palette'))
        if not palette:continue
        data=states.get('data',states.get('BlockStates',[]))
        bits=max(4,(len(palette)-1).bit_length())
        per=64//bits
        names=[]
        for entry in palette:
            # Modern NBT wraps scalar entries in mixed lists under the empty key.
            if isinstance(entry,dict) and set(entry)=={""}:entry=entry[""]
            if isinstance(entry,str):
                names.append(entry.removeprefix("minecraft:"))
                continue
            name=(entry.get('id') or entry['Name']).removeprefix('minecraft:')
            props=entry.get('properties',entry.get('Properties',{}))
            if props:name+='['+','.join(k+'='+v for k,v in sorted(props.items()))+']'
            names.append(name)
        result[s['Y']]=(names,data,bits,per)
    return result

def block(folder,x,y,z):
    sec=chunk(folder,x//16,z//16).get(y//16)
    if not sec:return 'air'
    palette,data,bits,per=sec
    i=(y%16)*256+(z%16)*16+x%16
    return palette[((data[i//per]>>(i%per*bits))&((1<<bits)-1)) if data else 0]

# Origin and extent in source block coordinates.
MAPS={'tdm':('TDM-master',-104,19,-216,129,39,97),
      'br':('BR-main',-11,53,-311,73,33,73)}

def export(mode,base):
    source,X,Y,Z,w,h,d=MAPS[mode]
    folder=base/source/'playzone/region'
    palette={'air':0}
    ids=bytearray()
    removed=0
    def sample(x,y,z):
        nonlocal removed
        state=block(folder,X+x,Y+y,Z+z)
        name=state.split('[')[0]
        if 'command_block' in name:
            removed+=1
            return 'stone'
        if name in ('structure_block','jigsaw','spawner','tnt'):return 'stone'
        if y==0 and state=='air':return 'stone'
        if x in (0,w-1) or z in (0,d-1):return 'barrier'
        if mode=='tdm' and (x,y,z) in [(12,7,28),(116,5,63)]:return 'smooth_stone'
        # Keep two spawn columns clear of grass on the north shore.
        if mode=='br' and y==6 and (x,z) in [(36,15),(43,20)] and name=='grass':
            return 'air'
        if mode=='br' and y==5 and (x,z) in [(36,36),(36,28),(36,44)]:
            return 'gold_block' if z==36 else 'lime_concrete'
        return state
    for y,z,x in itertools.product(range(h),range(d),range(w)):
        state=sample(x,y,z)
        ids.extend(struct.pack('>H',palette.setdefault(state,len(palette))))
    out=Path(__file__).resolve().parents[1]/'src/main/resources/maps'
    out.mkdir(parents=True,exist_ok=True)
    raw=struct.pack('>4H',w,h,d,len(palette))+b''.join(p.encode('ascii')+b'\n' for p in palette)+ids
    (out/(mode+'.gz')).write_bytes(gzip.compress(raw,mtime=0))
    print(mode,w,h,d,len(palette),'states, removed',removed,'command blocks')
    if mode=='br':
        for z in [28,36,44]:
            print(z,[block(folder,X+36,y,Z+z) for y in range(58,62)])
if __name__=='__main__':
    for mode in MAPS:export(mode,Path(sys.argv[1] if len(sys.argv)>1 else '..'))
