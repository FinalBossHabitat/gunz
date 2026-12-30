"""Import firearm settings and only the sounds and models referenced by them."""
from pathlib import Path
import collections, json, os, re, shutil, subprocess, sys
root=Path(__file__).resolve().parents[1]
src=Path(sys.argv[1]).resolve() if len(sys.argv)>1 else root.parent/'Asset/TDM'
base=src/'TDM-master/plugins/WeaponMechanics'
libs=root/'test-server/libraries'
java=root/'test-server/.java25/bin/java'
cp=os.pathsep.join(str(f) for name in ('snakeyaml','gson') for f in libs.rglob(name+'-*.jar'))
data=json.loads(subprocess.check_output([str(java),'-cp',cp,str(root/'tools/ReadWeapons.java'),base/'weapons',base/'projectiles',src/'BR-main/plugins/CrackShot/weapons']))
packs={'tdm':'TDM_41A','br':'BR_5B'}
def pack(ns):return Path(packs[ns])/'assets/minecraft'
def load(file):return json.loads(file.read_text(encoding='utf-8-sig'))
def save(file,data):file.write_text(json.dumps(data,ensure_ascii=False,indent=2)+'\n')
def copy(path):
    out=root/'inputs'/path.relative_to(src)
    out.parent.mkdir(exist_ok=True,parents=True)
    shutil.copyfile(path,out)
registry=[]
defs={ns:load(src/pack(ns)/'sounds.json') for ns in packs}
# The BR pack contains the clip, but omits the event from sounds.json.
defs['br'].setdefault('item_91',{'sounds':['custom/item_91']})
sounds={}
audio={}
warnings=[]
stats={}
br_materials={}
profiles=[]
def add_model(ns,ident,path):
    folder=src/pack(ns)
    parent=folder/'models/item'
    obj=load(path)
    if not obj.get('elements'):
        path=folder/'models'/(obj['parent']+'.json')
        obj=load(path)
    assert obj.get('elements'),path
    copy(path)
    for v in set(obj['textures'].values()):
        p=folder/f'textures/{v}.png'
        copy(p)
        if Path(str(p)+'.mcmeta').exists():copy(Path(str(p)+'.mcmeta'))
    registry.append([ns,packs[ns],ident,path.relative_to(parent).with_suffix('').as_posix()])
for team in ('red','blue','boss','hunter'):
    for role in ('assaultman','sniper','heavygunner','grenadier','shotgun','agent','medic','assassin'):
        helmet=team+'_'+role
        add_model('tdm',helmet,src/pack('tdm')/'models/item/helmets'/(helmet+'.json'))
def custom(ns,k):
    if k not in defs[ns]:
        if '.' in k:return 'minecraft:'+k
        warnings.append(ns+' sound missing: '+k)
        return None
    key=ns+'.'+k.lower()
    if key not in sounds:
        tracks=[]
        for entry in defs[ns][k]['sounds']:
            assert isinstance(entry,str),entry
            file=src/pack(ns)/('sounds/'+entry+'.ogg')
            if not file.is_file():
                warnings.append('missing '+entry);continue
            copy(file)
            dest=ns+'/'+entry.lower()
            audio[dest]=str(file.relative_to(src))
            tracks.append('gunz:'+dest)
        if not tracks:return None
        sounds[key]={'sounds':tracks}
    return 'gunz:'+key
legacy=dict(EXPLODE='entity.generic.explode',BAT_TAKEOFF='entity.bat.takeoff',FIRE_IGNITE='item.flintandsteel.use',FIRE='block.fire.ambient',HURT_FLESH='entity.player.hurt',DOOR_CLOSE='block.wooden_door.close',DOOR_OPEN='block.wooden_door.open',NOTE_STICKS='block.note_block.hat',NOTE_SNARE_DRUM='block.note_block.snare',SHOOT_ARROW='entity.arrow.shoot',PISTON_EXTEND='block.piston.extend',PISTON_RETRACT='block.piston.contract',FIZZ='block.fire.extinguish',CHICKEN_EGG_POP='entity.chicken.egg',IRONGOLEM_THROW='entity.iron_golem.attack',ORB_PICKUP='entity.experience_orb.pickup',CLICK='ui.button.click',SKELETON_WALK='entity.skeleton.step',LEVEL_UP='entity.player.levelup')
def vanilla(name):
    name=name.upper()
    if name in legacy:return 'minecraft:'+legacy[name]
    return 'minecraft:'+name.lower().replace('_','.').replace('note.block','note_block').replace('iron.golem','iron_golem').replace('loading.start','loading_start').replace('loading.end','loading_end').replace('equip.elytra','equip_elytra')
def cue(key,vol=1,pitch=1,delay=0,noise=0):
    return dict(key=key,volume=float(vol),pitch=float(pitch),delay=int(delay),noise=float(noise))
def wm(events,offset=0):
    out=[]
    for line in events or []:
        if not line.startswith(('Sound{','CustomSound{')):continue
        a=dict(re.findall(r'(\w+)=([^,}]+)',line))
        key=custom('tdm',a['sound']) if line.startswith('Custom') else vanilla(a['sound'])
        if key:out.append(cue(key,a.get('volume',1),a.get('pitch',1),offset+int(a.get('delayBeforePlay',0)),a.get('noise',0)))
    return out
def cs(line,offset=0):
    out=[]
    for part in (line or '').split(','):
        if not part:continue
        name,vol,pitch,delay=part.strip().split('-')
        out.append(cue(vanilla(name),vol,pitch,offset+int(delay)))
    return out
def scales(mapping):
    return [float(str((mapping or {}).get(k,'100%')).rstrip('%'))/100 for k in ['Zooming','Sneaking','Standing','Walking','Sprinting','In_Midair','Gliding','Riding']]
def register(id,zoom,wait,mag,reload,delay,**props):
    assert id not in stats,id
    for effect in ('blind','slow','healing','absorption','absorptionTicks'):
        props.setdefault(effect,0)
    stats[id]=props
    profiles.append(','.join(map(str,[id,zoom,wait,mag,max(1,reload),max(1,delay)])))
projectiles={n:v['Projectile'].get('Projectile_Settings',{}) for k,group in data.items() if k.startswith('projectiles/') for n,v in group.items() if 'Projectile' in v}
for path,group in data.items():
    if not path.startswith('weapons/'):continue
    for name,c in (group or {}).items():
        r=c.get('Reload',{})
        if 'Shoot' not in c or not r.get('Magazine_Size'):continue
        key=Path(path).stem.lower()
        model={'mediguns':'med-s','medigunh':'med-h','witherskeleton':'wither_skeleton'}.get(key,key)
        ident=model.replace('-','_')
        scope=c.get('Scope',{})
        for suffix in (['','_aim','_reload'] if scope else ['','_reload']):
            [file]=(src/pack('tdm')/'models/item/weapon').rglob(model+suffix+'.json')
            add_model('tdm',ident+suffix,file)
        a=c['Shoot']; action=c.get('Firearm_Action',{})
        recoil=a['Recoil']; spread=a['Spread']
        projectile=projectiles.get(c.get('Projectile','').split('.')[0],{})
        fire=wm(a.get('Mechanics'))
        opening=action.get('Open',{})
        cycle=wm(opening.get('Mechanics'))+wm(action.get('Close',{}).get('Mechanics'),opening.get('Time',0))
        damage=c.get('Damage',{})
        blast=c.get('Explosion',{})
        effects={}
        if 'Base_Explosion_Damage' in damage:
            effects['blastDamage']=damage['Base_Explosion_Damage']
        for region in ('Head','Feet',''):
            for line in (damage.get(region,{}) if region else damage).get('Mechanics',[]):
                match=re.search(r'Potion\{potion=(\w+),\s*level=(\d+),\s*time=(\d+)',line)
                if not match:continue
                name,level,duration=match.groups()
                if name=='BLINDNESS' and region=='Head':effects['blind']=int(duration)
                if name=='SLOW' and region=='Feet':effects['slow']=int(duration)
                if name=='HEAL':effects['healing']=4*2**(int(level)-1)
                if name=='ABSORPTION':effects.update(absorption=4*int(level),absorptionTicks=int(duration))
        register('tdm/'+ident,scope.get('Zoom_Amount',1),scope.get('Shoot_Delay_After_Scope',0),r['Magazine_Size'],r['Reload_Duration'],a['Delay_Between_Shots'],
            **effects,radius=blast.get('Explosion_Type_Data',{}).get('Radius',0),impact=wm(blast.get('Mechanics')),arming=0,
            equip=c.get('Info',{}).get('Weapon_Equip_Delay',0),acquire=[],
            fire=fire,cycle=cycle,load=wm(r.get('Start_Mechanics')),finish=wm(r.get('Finish_Mechanics')),
            aim=wm(scope.get('Mechanics')),unAim=wm(scope.get('Zoom_Off',{}).get('Mechanics')),
            automatic=a.get('Fully_Automatic_Shots_Per_Second',0),burst=1,gap=1,
            pellets=a['Projectiles_Per_Shot'],speed=a['Projectile_Speed'],gravity=projectile.get('Gravity',0),
            drag=projectile.get('Drag',{}).get('Base',1),lifetime=projectile.get('Maximum_Alive_Ticks',20),
            limit=projectile.get('Maximum_Travel_Distance',300),density=projectile.get('Size',0.1),
            spread=spread['Base_Spread'],spreadScale=scales(spread.get('Modify_Spread_When')),
            vertical=recoil['Vertical'],horizontal=recoil['Horizontal'],recoilScale=scales(recoil.get('Modify_Recoil_When')),
            recover=round(recoil.get('Recover_Time',0)/50),perLoad=r['Ammo_Per_Reload'],
            damage=damage.get('Base_Damage',0),drop=[list(map(float,p.split())) for p in damage.get('Dropoff',[])],
            source=path,aimModel=ident+'_aim' if scope else '',reloadModel=ident+'_reload')
# The pack contains additional sight assets with no WeaponMechanics YAML.
weapon_dir=src/pack('tdm')/'models/item/weapon'
sights={f.stem[:-4].replace('-','_'):f for f in sorted(weapon_dir.rglob('*_aim.json'))}
existing={row[2] for row in registry if row[0]=='tdm'}
for key,file in sights.items():
    if key+'_aim' not in existing:add_model('tdm',key+'_aim',file)
for path,group in data.items():
    if not path.startswith('weapons/') or Path(path).stem in ('TT','0_Melee','11_Horse car','Unuse_Assassin'):continue
    for name,c in (group or {}).items():
        r=c.get('Reload',{})
        if not r.get('Reload_Amount') or not r.get('Reload_Duration'):continue
        ident=name.lower().replace('-','_')
        file=src/pack('br')/('models/item/'+c['Item_Information']['Item_Type']+'.json')
        add_model('br',ident,file)
        if not (ident.startswith('u') and name[1:] in group):
            br_materials[c['Item_Information']['Item_Type']]='br/'+ident
        a=c['Shooting']; scope=c.get('Scope',{}); action=c.get('Firearm_Action',{})
        fire=cs(a.get('Sounds_Shoot'))
        for line in c.get('Extras',{}).get('Run_Command',[]):
            match=re.search(r'playsound (?:minecraft:)?([^ ]+) \w+ @a ~ ~ ~ ([\d.]+) ([\d.]+)',line)
            if match:
                key=custom('br',match[1])
                if key:fire.append(cue(key,match[2],match[3]))
        opening=action.get('Open_Duration',0);close=action.get('Close_Duration',0)
        blast=c.get('Explosions',{})
        each=r.get('Reload_Bullets_Individually',False)
        per=1 if each else r['Reload_Amount']
        ammo=r['Reload_Amount']
        burst=c.get('Burstfire',{})
        spread=a.get('Bullet_Spread',0)
        spreadMods=[scope.get('Zoom_Bullet_Spread',spread)/(spread or 1),c.get('Sneak',{}).get('Bullet_Spread',spread)/(spread or 1)]+[1]*6
        mirror=ident[1:] if ident.startswith('u') and name[1:] in group else ident
        mirror={'ump45':'ump_45','vector45':'vector','witherskeleton':'wither_skeleton','m79gl':'m79',
                'm4a1':'m4','m32msgl':'m32mgl','sxssg':'sxs_sg','onyxb':'onyxblaster'}.get(mirror,mirror)
        scoped=scope.get('Enable',False)
        if mirror in sights and mirror+'_reload' not in existing:
            f=sights[mirror]
            add_model('tdm',mirror+'_reload',f.with_name(f.name.replace('_aim','_reload')))
            existing.add(mirror+'_reload')
        if scoped and mirror not in sights:
            add_model('br',ident+'_aim',file)
        aim=cs(scope.get('Sounds_Toggle_Zoom'))
        actionSounds=cs(action.get('Sound_Open'))+cs(action.get('Sound_Close'),opening)
        auto=c.get('Fully_Automatic',{})
        lore=c['Item_Information'].get('Item_Lore','')
        rpm=re.search(r'RPM &.([0-9]+)',lore)
        rate=min(20,round(int(rpm[1])/60)) if rpm else auto.get('Fire_Rate',0)
        register('br/'+ident,round(1/(1-.075*scope.get('Zoom_Amount',0)),3) if scoped else 1,0,ammo,r['Reload_Duration'],a.get('Delay_Between_Shots',1),
            radius=blast.get('Explosion_Radius',0) if blast.get('Enable') else 0,impact=cs(blast.get('Sounds_Explode')),arming=blast.get('Projectile_Activation_Time',0),
            equip=0,acquire=cs(c['Item_Information'].get('Sounds_Acquired')),
            fire=fire,cycle=actionSounds if action.get('Type')=='pump' else [],
            load=cs(r.get('Sounds_Reloading')),finish=cs(action.get('Sound_Close')),aim=aim,unAim=aim,
            automatic=rate if auto.get('Enable') else 0,burst=burst.get('Shots_Per_Burst',1),gap=burst.get('Delay_Between_Shots_In_Burst',1),
            pellets=a.get('Projectile_Amount',1),speed=a.get('Projectile_Speed',100)*2,gravity=1,drag=.99,lifetime=a.get('Removal_Or_Drag_Delay','20').split('-')[0] if isinstance(a.get('Removal_Or_Drag_Delay','20'),str) else 20,limit=300,density=.12,
            spread=spread,spreadScale=spreadMods,vertical=[a.get('Recoil_Amount',.6)],horizontal=[0],recoilScale=[1]*8,
            recover=5,perLoad=per,damage=a.get('Projectile_Damage',0),drop=[],source=path,
            aimModel=(mirror+'_aim' if mirror in sights else 'br/'+ident+'_aim') if scoped else '',
            reloadModel=mirror+'_reload' if mirror+'_reload' in existing else '')
# Quick actions use a separate index so they cannot be selected as magazine weapons.
quick={}
for action,filename,model in [('baton','Baton','0_melee/baton'),('grenade','Grenade','3_throw/grenade_primed')]:
    c=next(iter(data['weapons/'+filename+'.yml'].values()))
    a=c['Shoot']; damage=c['Damage']; blast=c.get('Explosion',{})
    projectile=projectiles[c['Projectile'].split('.')[0]]
    add_model('tdm',action,weapon_dir/(model+'.json'))
    quick[action]=dict(fire=wm(a['Mechanics']),impact=wm(blast.get('Mechanics')),
        bounce=wm(damage.get('Mechanics')) if action=='grenade' else [],
        interval=a['Delay_Between_Shots'],speed=a['Projectile_Speed'],gravity=projectile.get('Gravity',0),
        fuse=blast.get('Detonation',{}).get('Delay_After_Impact',0),
        radius=blast.get('Explosion_Type_Data',{}).get('Radius',0),
        damage=damage.get('Base_Explosion_Damage',damage['Base_Damage']),
        limit=projectile.get('Maximum_Travel_Distance',0),density=projectile['Size'],
        drag=1,lifetime=1,pellets=1,drop=[list(map(float,p.split())) for p in damage.get('Dropoff',[])],
        blind=20,slow=20)
save(root/'src/main/resources/actions.json',quick)
save(root/'inputs/models.json',registry)
save(root/'inputs/br_materials.json',br_materials)
save(root/'inputs/events.json',{'sounds':sounds,'audio':audio})
save(root/'src/main/resources/weapons.json',stats)
(root/'src/main/resources/scopes.csv').write_text('\n'.join(profiles)+'\n')
print(collections.Counter(k.split('/')[0] for k in stats),len(registry),'models',len(audio),'clips')
print('No shot cues:',[k for k,v in stats.items() if not v['fire']])
print('Warnings:',set(warnings))

import csv
with (root/'WEAPONS.csv').open('w',encoding='utf-8-sig',newline='') as f:
    writer=csv.writer(f)
    writer.writerow(['무기 ID','배율','조준 대기(틱)','탄창','장전(틱)','발사 간격(틱)','자동(발/초)','점사 발수','발사체 수','장전당 탄수','발사음 수','장전음 수','폭발 반경','조준 모델','장전 모델','원본 설정'])
    for row in profiles:
        columns=row.split(',')
        v=stats[columns[0]]
        writer.writerow(columns+[v['automatic'],v['burst'],v['pellets'],v['perLoad'],len(v['fire']),len(v['load']),v['radius'],v['aimModel'],v['reloadModel'],v['source']])
