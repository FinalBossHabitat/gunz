"""Convert the original charged-crossbow poses to generic held-item space."""
import math

# FirstPersonHandsAndItemsRenderer, 26.4.1. Item JSON uses sixteenths of a block.
ARM_X,ARM_Y=0.56*16,-0.52*16
CROSSBOW_X=-0.641864*16
def crossbow(pose):
    x,y,z=pose['translation']
    a=math.radians(10)
    c,s=math.cos(a),math.sin(a)
    # Compose Ry(10) with the model's XYZ rotation, including tilted pistols.
    pitch,yaw,roll=map(math.radians,pose.get('rotation',[0,0,0]))
    cp,sp,cy,sy=math.cos(pitch),math.sin(pitch),math.cos(yaw),math.sin(yaw)
    angles=[math.atan2(sp*cy,c*cp*cy-s*sy),math.asin(c*sy+s*cp*cy),
            roll+math.atan2(s*sp,c*cy-s*cp*sy)]
    return dict(pose,translation=[round(CROSSBOW_X+c*x+s*z,6),y,round(c*z-s*x,6)],
                rotation=[round(math.degrees(t),6) for t in angles])

# BR models without a matching TDM sight. (height above model origin, XY scale)
# Keep the top of solid sights just below the reticle and compress barrel depth.
SIGHTS={
    'usp9':(.11,3), 'm1911':(.41,3), '44mag':(.41,3), 'g18':(.46,3),
    'supershorty':(.55,2.6), 'mp5':(3.2,1.4), 'celebration':(6.55,1.2),
    'tokarev_33':(.41,3), 'marker':(-1.3,2), 'vss':(.36,3),
    'mk11':(2.45,2.4), 'tankgewehr':(3.45,1.8), 'm82':(2.8,2.2),
    'smawrl':(.7,1.5), 'striker':(.82,2.4)
}
def first_person(ns,name,model):
    display=model.setdefault('display',{})
    if ns=='tdm' and name.endswith('_aim'):
        pose=crossbow(display['firstperson_righthand'])
    elif ns=='br' and name.endswith('_aim'):
        key=name[:-4]
        h,scale=SIGHTS[key if key in SIGHTS else key.removeprefix('u')]
        pose={'rotation':[0,0,0],'translation':[-ARM_X,round(-ARM_Y-h*scale,5),4],
              'scale':[scale,scale,.36]}
    else:
        return
    # The client mirrors translation X and rotation Y/Z for left-handed players.
    display['firstperson_righthand']=display['firstperson_lefthand']=pose
