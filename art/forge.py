"""Run with blender -b -t 8 --factory-startup -P art/forge.py. All dimensions in metres."""
import bpy,bmesh,struct,math,random
from mathutils import Vector, Quaternion
from mathutils.bvhtree import BVHTree
from math import pi,sin,cos
from pathlib import Path
root=Path(__file__).resolve().parents[1]
bpy.ops.wm.read_factory_settings(use_empty=True)
scene=bpy.context.scene
scene.render.engine='CYCLES'
scene.cycles.samples=96
scene.cycles.use_denoising=True
scene.render.resolution_x=920
scene.render.resolution_y=900
scene.render.resolution_percentage=100
scene.world=bpy.data.worlds.new('Skylight')
scene.world.color=(.43,.56,.76)
scene.view_settings.view_transform='AgX'
scene.view_settings.look='AgX - Medium High Contrast'
materials={}
def mat(name,hexcode,m=.3,r=.38,kind=0):
    rgb=tuple(int(hexcode[i:i+2],16)/255 for i in (0,2,4))
    col=tuple(x**2.2 for x in rgb)+(1,)
    a=bpy.data.materials.new(name);a.use_nodes=True
    a.diffuse_color=col
    b=a.node_tree.nodes.get('Principled BSDF')
    for k,v in [('Base Color',col),('Metallic',m),('Roughness',r)]:b.inputs[k].default_value=v
    if kind==2:
        b.inputs['Emission Color'].default_value=col;b.inputs['Emission Strength'].default_value=4
    materials[name]=(rgb,kind)
    return a
paint=mat('Desert CARC','ac9b72',.12,.74,1)
ink=mat('Graphite','1b202b',.43)
steel=mat('Blued steel','525854',.68,.32,3)
rim=mat('Alloy','acb5ba',.8,.29,3)
dark=mat('Recess','090e18',.19)
tyre=mat('Rubber','24252c',0,.74,4)
tread=mat('Tread','313139',0,.84,4)
white=mat('Ceramic','fff0d2')
glass=mat('Polarized','254249',.62,.13,5)
red=mat('Brake LED','ff240c',0,.32,2)
led=mat('LED','a9fbff',0,.3,2)
orange=mat('Tank','e34119',.26)
hazard=mat('Oxide','ba2a22')
groups={}
def group(name):
    global bucket
    bucket=bpy.data.collections.new(name)
    scene.collection.children.link(bucket)
    groups[name]=[]
def mesh(name,verts,faces,m,bev=0):
    data=bpy.data.meshes.new(name);data.from_pydata(verts,[],faces)
    bm=bmesh.new();bm.from_mesh(data);bmesh.ops.recalc_face_normals(bm,faces=bm.faces[:]);bm.to_mesh(data);bm.free()
    obj=bpy.data.objects.new(name,data);bucket.objects.link(obj);data.materials.append(m)
    if bev:
        mod=obj.modifiers.new('Machined edge','BEVEL');mod.width=bev;mod.segments=1;mod.limit_method='ANGLE'
    groups[bucket.name].append(obj)
    return obj
def hull(name,m,sections,bev=.014):
    # Height, half width, back, front and clipped corner length
    v=[];f=[]
    for z,x,a,b,t in sections:
        v.extend([(u,y,z) for u,y in [(-x+t,a),(x-t,a),(x,a+t),(x,b-t),(x-t,b),(-x+t,b),(-x,b-t),(-x,a+t)]])
        if len(v)>8:
            j=len(v)-16
            f.extend((j+i,j+(i+1)%8,j+(i+1)%8+8,j+i+8) for i in range(8))
    f+=[tuple(range(7,-1,-1)),tuple(range(len(v)-8,len(v)))]
    return mesh(name,v,f,m,bev)
def block(m,x,y,z,w,d,h,b=0,rot=None,name='Panel'):
    v=[(i*w*.5,j*d*.5,k*h*.5) for k in (-1,1) for i,j in [(-1,-1),(1,-1),(1,1),(-1,1)]]
    f=[(0,1,2,3),(4,5,6,7)]+[(i,(i+1)%4,(i+1)%4+4,i+4) for i in range(4)]
    o=mesh(name,v,f,m,b);o.location=(x,y,z)
    if rot:o.rotation_euler=rot
    return o
def rod(m,a,b,r,n=12,r2=None,name='Tube'):
    a=Vector(a);b=Vector(b);axis=b-a;q=axis.to_track_quat('Z','Y')
    v=[s+q@Vector((R*cos(i*2*pi/n),R*sin(i*2*pi/n),0)) for s,R in [(a,r),(b,r2 or r)] for i in range(n)]
    f=[(i,(i+1)%n,n+(i+1)%n,n+i) for i in range(n)]+[tuple(range(n)),tuple(range(n,2*n))]
    return mesh(name,v,f,m)
def axle():
    for k in (-1,1):
        x=k*1.09; z=.51
        def disk(m,start,end,r,r2=None,n=18):
            rod(m,(x+k*start,0,z),(x+k*end,0,z),r,n,r2)
        disk(tyre,-.25,.19,.483);disk(tyre,.19,.26,.482,.411)
        disk(dark,.258,.267,.345);disk(steel,.269,.279,.299);disk(ink,.28,.289,.244)
        disk(rim,.29,.305,.134, .104,8)
        for j in range(18):
            a=2*pi*j/18
            block(tread,x,-.479*sin(a),z+.479*cos(a),.494,.116,.066,rot=(a,0,0))
            if j%3==0:
                block(steel,x+k*.293,-.194*sin(a),z+.194*cos(a),.027,.075,.18,rot=(a,0,0))
group('Axle');axle()
# Six-wheel reconnaissance vehicle. The rear deck faces the chase camera.
canvas=mat('Webbing','756748',0,.82)
cloth=mat('Stowed canvas','686245',0,.85)
edge=mat('Phosphate','46473b',.39,.61)
bolt=mat('Fasteners','9d9986',.57,.48,3)
mark=mat('Identification','efdba9',.05,.8)
amber=mat('Marker','f49726',.23,.4,2)
def grip(x,y,z,w,m=edge):
    for k in (-1,1): rod(m,(x+k*w/2,y,z),(x+k*w/2,y,z+.065),.015,6)
    rod(m,(x-w/2,y,z+.065),(x+w/2,y,z+.065),.016,6)
def hatch(x,y,z,r):
    for matl,d,h in [(dark,1,.035),(edge,.934,.037),(paint,.842,.029)]:
        rod(matl,(x,y,z),(x,y,z+h),r*d,20)
        z+=h
    block(edge,x,y+r*.71,z,.33,.065,.053,.008)
    grip(x,y-r*.34,z,.18)
    for i in range(8):
        a=pi*i/4
        block(bolt,x+cos(a)*r*.89,y+sin(a)*r*.89,z-.026,.033,.033,.024)
def bundle(x,y,z,w,r):
    rod(cloth,(x-w/2,y,z),(x+w/2,y,z),r,12)
    for k in (-1,1):
        u=x+k*w*.31
        rod(ink,(u-.03,y,z),(u+.03,y,z),r+.011,12)
        block(bolt,u,y-.067,z+r,.047,.059,.015)
        rod(canvas,(x+k*w*.49,y,z),(x+k*w*.525,y,z),r*.94,12,r*.74)
        rod(edge,(x+k*w*.525,y,z),(x+k*w*.541,y,z),r*.48,10)
group('Rover')
hull('V keel',ink,[(.24,.67,-1.74,1.66,.18),(.77,1.065,-2.13,2.15,.17),(1.13,1.11,-2.13,2.2,.2)])
hull('Welded glacis',paint,[(.79,1.012,-2.111,2.101,.14),(1.153,1.237,-2.15,2.193,.17),(1.5,1.049,-2.046,1.587,.185)],.027)
hull('Deck gasket',edge,[(1.496,1.049,-2.045,1.591,.188),(1.533,1.042,-2.04,1.57,.184)],.008)
hull('Upper deck',paint,[(1.53,1.021,-2.024,1.56,.169),(1.585,1.005,-2.013,1.545,.165)],.012)
# Ramp with recessed armored door, drop-down step and inspection slit.
block(edge,0,-2.137,.919,1.41,.109,1.054,.053)
block(paint,0,-2.198,.921,1.266,.047,.924,.036)
block(ink,0,-2.227,1.177,.517,.037,.181,.019)
block(glass,0,-2.25,1.171,.439,.015,.108)
block(edge,0,-2.247,1.287,.611,.126,.039)
block(edge,0,-2.213,.42,1.44,.21,.104,.022)
for j in range(3):block(edge,0,-2.232,.658+j*.098,.857,.027,.032)
for k in (-1,1):
    rod(edge,(k*.18,-2.265,.508),(k*.49,-2.265,.508),.055,9)
    for i in range(4):block(bolt,k*.565,-2.23,.603+i*.215,.044,.033,.044)
    block(tyre,k*1.115,-1.923,.633,.477,.072,.881)
    block(edge,k*1.114,-1.974,.981,.459,.103,.108)
    # Three articulated fender plates and bolted applique skirts.
    for j in (-1,0,1):
        y=j*1.249
        block(tyre,k*1.14,y,1.083,.546,1.238,.102,.02)
        block(paint,k*1.152,y,1.215,.532,1.216,.239,.037)
        block(paint,k*1.272,y,1.367,.294,1.193,.122,.022,rot=(0,k*.31,0))
        for t in (-1,1):
            block(edge,k*1.419,y+.403*t,1.207,.035,.115,.151)
            block(bolt,k*1.279,y+.504*t,1.434,.052,.052,.035)
    block(ink,k*.891,-2.121,1.034,.349,.169,.296,.022)
    for j in (0,1):
        x=k*(.819+.141*j)
        rod(red if j==0 else amber,(x,-2.209,1.063),(x,-2.231,1.063),.056,10)
    for j in (-1,1):block(edge,k*.89,-2.229,1.057+j*.085,.347,.037,.025)
    block(steel,k*.861,-2.079,.653,.165,.273,.201,.021)
    rod(bolt,(k*.866,-2.201,.658),(k*.866,-2.287,.658),.061,8)
    # Deck lockers, tiedowns, lights and rear-facing whip aerials.
    for j in range(3):
        y=-.597+j*.663
        block(edge,k*1.109,y,1.485,.372,.638,.231,.019)
        block(paint,k*1.109,y,1.609,.387,.639,.053,.011)
        block(bolt,k*1.302,y,1.559,.023,.109,.089)
    rod(ink,(k*.886,-.915,1.59),(k*.886,-.915,1.827),.062,8)
    rod(edge,(k*.886,-.915,1.827),(k*1.018,-1.217,3.052+k*.28),.016,6,.008)
    block(mark,k*1.128,1.324,1.443,.278,.099,.04)
    block(ink,k*.902,1.946,1.332,.28,.22,.161)
    block(led,k*.902,2.061,1.34,.171,.022,.064)
    # Forward periscope bank.
    for j in range(3):
        block(edge,k*(.22+j*.242),1.327,1.635,.213,.214,.115,.019)
        block(glass,k*(.22+j*.242),1.436,1.642,.156,.021,.061)
    block(ink,k*.39,-1.489,1.602,.724,.795,.037,.012)
    for j in range(10):
        block(edge,k*.39,-1.817+j*.073,1.635,.697,.036,.056,rot=(.34,0,0))
    for j in (-1,1):block(bolt,k*.39+j*.302,-1.488,1.667,.019,.782,.021)
    block(paint,k*.912,-1.556,1.599,.225,.831,.051,.02)
    grip(k*.905,-1.781,1.627,.132)
    for j in range(3):
        block(edge,k*1.166,-1.7+j*.233,1.463,.243,.17,.094)
    # Rear white tactical recognition chevron.
    block(mark,k*.127,-2.25,.971,.269,.021,.05,rot=(0,k*.416,0))
# External stowage and tie-down rack.
bundle(.425,-.882,1.794,.661,.159)
for i in range(2):
    x=-.59+i*.303
    block(cloth,x,-.91,1.763,.284,.28,.32,.041)
    block(canvas,x,-.91,1.917,.251,.28,.069,.026)
    block(ink,x,-.913,1.949,.044,.293,.012)
    block(ink,x,-1.057,1.797,.044,.021,.294)
    block(bolt,x,-1.073,1.82,.064,.017,.065)
for i in (-1,0,1):rod(edge,(i*.771,-1.099,1.595),(i*.771,-1.099,1.89),.02,6)
rod(edge,(-.792,-1.099,1.89),(.792,-1.099,1.89),.022,7)
# Turret race, laminated flanks, independent sight head and smoke pots.
rod(ink,(0,.192,1.577),(0,.192,1.704),.713,24)
rod(edge,(0,.192,1.704),(0,.192,1.751),.679,24)
hull('Weapon station',paint,[(1.743,.772,-.547,.887,.177),(1.983,.806,-.58,.917,.233),(2.174,.637,-.468,.715,.19)],.027)
hatch(-.195,.068,2.174,.322)
for k in (-1,1):
    block(edge,k*.604,-.269,2.149,.081,.344,.074)
    for j in range(3):
        y=-.28+j*.24
        rod(edge,(k*.715,y,1.96),(k*.854,y+.127,2.189),.074,8)
        rod(dark,(k*.853,y+.127,2.188),(k*.866,y+.14,2.212),.059,8)
    block(canvas,.416*k,-.564,1.958,.319,.083,.159,.017)
    for j in range(3):block(edge,k*.416,-.611,1.917+j*.044,.278,.027,.019)
rod(edge,(.347,.224,2.156),(.347,.224,2.293),.177,12)
block(paint,.347,.237,2.389,.339,.327,.247,.036)
block(ink,.347,.065,2.385,.274,.034,.129)
block(glass,.347,.044,2.387,.201,.024,.083)
grip(.346,-.251,2.175,.19)
group('Barrel')
for a,b,r,m in [(.42,.94,.178,ink),(.94,1.02,.186,edge),(1.02,1.88,.113,steel),(1.84,2.29,.156,ink),(2.16,2.23,.163,edge),(2.291,2.297,.119,dark)]:
    rod(m,(0,a,1.964),(0,b,1.964),r,12)
for y in (1.11,1.765):rod(edge,(0,y,1.964),(0,y+.073,1.964),.129,12)
for j in range(3):block(dark,0,1.931+j*.086,2.113,.115,.047,.023)
group('Pods')
for k in (-1,1):
    block(ink,.99*k,-.19,1.623,.46,1.48,.65,.08)
    block(steel,.99*k,-.207,1.891,.486,1.42,.19,.044)
    for j in range(3):
        rod(rim,(.99*k,-.92,1.449+j*.168),(.99*k,-.976,1.449+j*.168),.096,10)
        rod(dark,(.99*k,-.984,1.449+j*.168),(.99*k,-.99,1.449+j*.168),.068,10)
        block(ink,.99*k,-.44+j*.143,1.991,.32,.072,.023)
    block(paint,.99*k,.222,1.991,.433,.186,.021)
group('Tanker')
# Saddle-mounted fuel tank. Leave the forward cab and windscreen clear.
rod(orange,(0,-1.89,2.135),(0,.398,2.135),.788,20)
for k in (-1,1):
    y=-.745+1.144*k
    rod(orange,(0,y,2.135),(0,y+.131*k,2.135),.788,20,.648)
    rod(edge,(0,y+.132*k,2.135),(0,y+.144*k,2.135),.376,16)
    rod(orange,(0,y+.145*k,2.135),(0,y+.169*k,2.135),.319,16)
    rod(steel,(k*.433,-1.955,2.871),(k*.433,.431,2.871),.029,6)
    for j in range(3):
        y=-1.732+j*.991
        rod(steel,(k*.433,y,2.704),(k*.433,y,2.871),.031,6)
        block(edge,k*.653,y,1.532,.378,.203,.461)
    block(ink,k*.796,-.673,1.538,.226,2.381,.156)
    for j in range(5):block(mark,k*.914,-1.517+j*.44,1.543,.017,.231,.073)
for y in (-1.817,-.785,.248):
    rod(edge,(0,y,2.135),(0,y+.113,2.135),.804,20)
    rod(bolt,(0,y+.019,2.135),(0,y+.094,2.135),.812,20)
for y in (-1.283,-.196):
    rod(edge,(0,y,2.897),(0,y,3.001),.247,12)
    rod(bolt,(0,y,3.001),(0,y,3.034),.221,12)
    block(ink,0,y,3.058,.332,.047,.044)
# Smaller convoy bodies share the wheel/weapon mounting frame.
group('Raider')
hull('Lower frame',ink,[(.29,.77,-1.74,1.88,.37),(1.07,1.12,-2.09,2.05,.32)],0)
hull('Armor',paint,[(.86,1.12,-1.95,2.03,.28),(1.22,1.19,-1.87,1.98,.34),(1.34,1.02,-1.72,1.76,.26)],0)
hull('Truck cab',paint,[(1.318,1.015,.59,1.88,.113),(1.646,.991,.592,1.85,.128)],.014)
hull('Armored glass',glass,[(1.633,.933,.64,1.799,.135),(2.029,.843,.673,1.564,.13)],.008)
hull('Cab roof',paint,[(2.014,.942,.585,1.623,.122),(2.111,.913,.623,1.576,.116)],.017)
rod(edge,(0,1.816,1.619),(0,1.575,2.041),.041,6)
block(edge,0,1.629,2.013,1.59,.149,.061)
for k in (-1,1):
    rod(paint,(k*.817,1.749,1.613),(k*.753,1.533,2.027),.058,6)
    rod(steel,(k*.874,1.19,1.849),(k*1.152,1.436,1.882),.026,6)
    block(edge,k*1.163,1.453,1.902,.132,.089,.24,.016)
    block(edge,k*.597,1.119,2.143,.087,.843,.083)
    block(amber,k*.688,1.577,2.081,.14,.056,.058)
    block(ink,k*1.031,.392,1.783,.116,.114,.974)
    rod(edge,(k*1.031,.392,2.247),(k*1.031,.288,2.425),.067,8)
for k in (-1,1):
    for j in (-1,0,1):
        rod(tyre,(k*.84,j*1.24,.504),(k*1.36,j*1.24,.504),.509,10)
        rod(steel,(k*1.36,j*1.24,.504),(k*1.38,j*1.24,.504),.28,8)
    block(ink,k*1.165,0,1.089,.42,3.54,.15)
    block(paint,k*1.165,0,1.181,.4,3.5,.115)
    block(ink,k*.787,1.912,1.133,.52,.28,.236)
    block(red,k*.787,2.057,1.146,.45,.03,.111)
    block(ink,k*.29,1.746,1.343,.13,.38,.022)
    block(ink,k*.41,-.14,1.344,.23,1.33,.041)
block(ink,0,2.035,.915,1.088,.129,.53)
for j in range(4):block(steel,0,2.112,.74+j*.102,.894,.057,.041)
group('Mantlet')
hull('Turret cheeks',paint,[(1.716,.974,-1.103,.939,.294),(1.967,.981,-1.11,.91,.347),(2.211,.759,-.88,.654,.287)],.023)
hatch(-.294,-.247,2.212,.324)
block(edge,.327,.068,2.264,.331,.478,.125,.022)
block(ink,.327,.254,2.358,.318,.214,.158)
block(glass,.327,.368,2.381,.236,.018,.094)
block(edge,0,-1.096,2.047,1.418,.228,.257)
for k in (-1,1):
    for j in range(4):
        block(paint,k*.936,-.64+j*.354,1.986,.221,.33,.347,.015,rot=(0,-k*.45,0))
        block(bolt,k*.871,-.64+j*.354,2.194,.06,.062,.044)
    for j in range(3):
        x=k*(.274+.173*j)
        block(edge,x,.771,2.088,.161,.33,.107,rot=(-.45,0,0))
        rod(steel,(k*.714,-.716+j*.19,2.11),(k*.949,-.668+j*.19,2.337),.067,8)
    rod(ink,(k*.63,-.77,2.17),(k*.671,-.847,2.924),.014,6)
    block(mark,k*.573,-.067,2.222,.086,.624,.022)
block(ink,0,.61,1.946,.82,.36,.4)
group('Drone')
hull('UAV',paint,[(1.345,.291,-.424,.49,.11),(1.708,.55,-.7,.591,.17),(1.896,.362,-.38,.24,.16)],.022)
block(ink,0,-.58,1.653,.65,.29,.22,.039)
block(red,0,-.738,1.663,.42,.054,.097)
for k in (-1,1):
    for j in (-1,1):
        rod(steel,(0,0,1.65),(k*.94,j*.597,1.67),.086,6)
        rod(ink,(k*.94,j*.597,1.58),(k*.94,j*.597,1.85),.156,10)
        rod(rim,(k*.94,j*.597,1.76),(k*.94,j*.597,1.801),.16,10)
# Mechanical detail for the upper deck and welded rear armor.
def resume(name):
    global bucket
    bucket=bpy.data.collections[name]
canvas=mat('Canvas','747058',0,.82)
bronze=mat('Brass','ba8234',.55)
khaki=mat('Field green','596046',.11,.76)
cloth=mat('Fatigues','373f32',0,.86)
visor=mat('Visor','28435a',.48,.18)
resume('Raider')
for k in (-1,1):
    block(steel,k*.909,1.55,1.328,.18,.39,.074)
    block(ink,k*.72,2.023,.641,.525,.14,.154)
    block(rim,k*.702,2.1,.655,.265,.043,.067)

    for j in range(4):
        block(steel,k*1.19,-1.29+j*.815,1.256,.349,.667,.062)
    block(steel,k*.583,-.271,1.344,.14,1.14,.086)
block(ink,0,1.887,1.423,1.014,.253,.076)
for j in range(6):block(steel,0,1.799+j*.034,1.466,.83,.014,.021)
# Armored fighting vehicle with steel tread links, road wheels and reactive tiles.
group('Tracks')
hull('Tracked hull',paint,[(.29,.79,-1.63,1.75,.19),(.881,1.343,-2.023,2.135,.19),(1.307,1.26,-1.96,1.693,.29)],.042)
hull('Engine deck',ink,[(1.286,1.15,-1.77,1.54,.13),(1.391,1.03,-1.68,1.32,.21)],.025)
for k in (-1,1):
    block(ink,1.144*k,0,.537,.607,4.156,1.01,.16)
    for j in range(6):
        y=-1.596+j*.64
        rod(steel,(k*1.407,y,.416),(k*1.479,y,.416),.321,10)
        rod(ink,(k*1.48,y,.416),(k*1.518,y,.416),.187,8)
        block(paint,1.38*k,y,1.112,.234,.579,.48,.05)
    for j in range(6):
        block(steel,k*1.146,2.064,.189+j*.137,.586,.093,.093)
    block(paint,k*1.173,.02,1.276,.601,4.07,.194,.048)
    block(ink,k*1.14,2.043,1.238,.526,.121,.188)
    block(red,k*1.14,2.111,1.245,.372,.045,.071)
    for j in range(4):
        block(paint,k*.768,-1.363+j*.853,1.405,.464,.78,.133,.026)
    for j in range(3):
        block(khaki,k*(.175+j*.309),1.776,1.238,.267,.563,.139,.037,(-.4,0,0))
    rod(steel,(k*.691,-1.169,1.42),(k*.841,-1.37,2.37),.023,6)
    block(canvas,k*.698,-1.598,1.539,.441,.482,.211,.028)
rod(ink,(0,0,1.38),(0,0,1.733),.9,14,.745)
for j in range(5):block(steel,0,-1.52+j*.098,1.413,.791,.056,.087)
# Combat crew. Torso is in a braced firing pose. Legs are independent for the walk cycle.
group('Infantry')
rod(cloth,(0,0,.79),(0,-.083,1.418),.192,8,.249)
block(khaki,0,-.093,1.207,.492,.315,.48,.064)
block(ink,0,-.265,1.21,.321,.097,.298,.035)
block(canvas,0,.138,1.223,.423,.235,.527,.049)
block(ink,0,-.082,.927,.468,.379,.127)
for k in (-1,1):
    block(canvas,.153*k,-.292,1.067,.111,.105,.204)
    block(khaki,.242*k,-.04,.919,.148,.25,.232)
    rod(cloth,(.245*k,-.089,1.38),(.298*k,-.236,1.164),.101,8,.079)
    rod(khaki,(.29*k,-.235,1.164),(.079*k,-.485+(.114*k),1.313),.079,8,.061)
    block(ink,.08*k,-.485+(.114*k),1.313,.111,.133,.124)
    block(hazard,.265*k,-.164,1.318,.149,.193,.089)
rod(ink,(0,-.106,1.413),(0,-.143,1.711),.139,10,.147)
rod(khaki,(0,-.14,1.636),(0,-.14,1.794),.182,10,.148)
rod(khaki,(0,-.14,1.794),(0,-.14,1.836),.15,10,.091)
block(visor,0,-.274,1.627,.265,.069,.105,.02)
block(red,0,-.312,1.632,.208,.024,.041)
block(ink,.061,-.49,1.374,.131,.65,.136)
block(steel,.061,-.49,1.46,.091,.161,.072)
rod(dark,(.061,-.74,1.38),(.061,-1.044,1.38),.043,8)
block(ink,.061,-.5,1.241,.093,.135,.241)
group('Boot')
rod(khaki,(0,0,.902),(0,-.104,.468),.123,8,.106)
rod(cloth,(0,-.104,.468),(0,.007,.135),.104,8,.079)
block(ink,0,-.18,.474,.181,.119,.202,.024)
block(ink,0,-.063,.103,.194,.343,.19,.022)
group('Carrier')
hull('Troop compartment',paint,[(1.3,1.012,-1.948,.542,.118),(2.123,.987,-1.924,.514,.156),(2.468,.829,-1.811,.417,.171)],.028)
block(edge,0,-.694,2.473,1.634,2.111,.07)
for k in (-1,1):
    block(steel,.801*k,-.681,2.53,.074,2.19,.123)
    for j in range(3):
        block(canvas,.952*k,-1.294+j*.813,1.862,.145,.619,.65)
    block(hazard,.532*k,-.696,2.543,.105,1.99,.054)
    for y in (-1.466,-.884,-.31,.19):block(ink,k*.956,y,2.204,.153,.321,.118)
hatch(0,-.221,2.514,.388)
bundle(0,-1.308,2.686,1.23,.159)
group('Scout')
# Open-bed reconnaissance rig with an elevated spare, rack and radio.
for k in (-1,1):
    block(paint,k*.919,-.682,1.557,.14,2.382,.411)
    rod(edge,(k*.866,.279,1.594),(k*.866,.279,2.164),.056,6)
    rod(edge,(k*.866,.279,2.164),(k*.866,-.799,1.659),.052,6)
    block(canvas,k*.7,-1.279,1.599,.296,.617,.403,.034)
rod(edge,(-.866,.279,2.164),(.866,.279,2.164),.054,6)
rod(tyre,(0,-.762,1.361),(0,-.762,1.703),.516,16)
rod(steel,(0,-.762,1.704),(0,-.762,1.742),.304,12)
rod(ink,(0,-.762,1.742),(0,-.762,1.757),.177,10)
block(paint,0,-1.849,1.568,1.731,.133,.396)
rod(edge,(-.794,-1.65,1.701),(-.911,-1.877,2.818),.023,6)

# Flatten evaluated modifiers once, bake directional occlusion in local space.
graph=bpy.context.evaluated_depsgraph_get()
def bake(name,objects):
    v=[];faces=[];shades=[]
    for ob in objects:
        eo=ob.evaluated_get(graph);data=eo.data;data.calc_loop_triangles()
        offset=len(v)
        v.extend([eo.matrix_world@p.co for p in data.vertices])
        for tri in data.loop_triangles:
            faces.append([offset+i for i in tri.vertices])
            shades.append(materials[data.materials[0].name])
    tree=BVHTree.FromPolygons(v,faces,all_triangles=True)
    rng=random.Random(42)
    rays=[Vector((rng.uniform(-1,1),rng.uniform(-1,1),rng.random()*.94+.06)).normalized() for _ in range(12)]
    out=bytearray()
    for face,(rgb,kind) in zip(faces,shades):
        a,b,c=[v[i] for i in face]
        n=(b-a).cross(c-a).normalized()
        q=n.to_track_quat('Z','Y')
        for pos in (a,b,c):
            pt=pos*.91+(a+b+c)*.03+n*.005
            occ=0
            for ray in rays:
                d=tree.ray_cast(pt,q@ray,.51)[3]
                if d is not None:occ+=1-d/.51
            ao=1-.79*occ/len(rays)
            out.extend(struct.pack('<3f3bB4B',pos.x,pos.z,pos.y,*[round(value*127) for value in (n.x,n.z,n.y)],round(ao*127),*[round(x*255) for x in rgb],kind))
    print(name,len(faces),'triangles')
    return out
with open(root/'app/src/main/assets/fleet.bin','wb') as file:
    for name,obs in groups.items():
        data=bake(name,obs);file.write(struct.pack('<I',len(data)));file.write(data)
# Set up a true three-quarter chase view for the editable studio scene.
for name in ['Raider','Mantlet','Tanker','Drone','Pods','Tracks','Infantry','Boot','Carrier','Scout']:
    bpy.data.collections[name].hide_render=True;bpy.data.collections[name].hide_viewport=True
for name,offsets in [('Axle',[-1.24,1.24]),('Barrel',[-.232,.232])]:
    for obj in groups[name]:
        if name=='Axle':
            for offset in offsets:
                cp=obj.copy();cp.location.y+=offset;scene.collection.objects.link(cp)
        else:
            obj.location.x+=offsets[0];cp=obj.copy();cp.location.x+=.464;scene.collection.objects.link(cp)
bpy.ops.mesh.primitive_plane_add(size=90,location=(0,0,-.01));bpy.context.object.data.materials.append(mat('Studio','404652',0))
def aim(o,target):o.rotation_euler=(Vector(target)-o.location).to_track_quat('-Z','Y').to_euler()
for xyz,power,size,c in [((5,3,6),1500,4,(1,.69,.39)),((-4,-2,7),920,5,(.65,.82,1)),((0,-6,4),385,6,(1,.79,.69))]:
    bpy.ops.object.light_add(type='AREA',location=xyz);l=bpy.context.object;l.data.energy=power;l.data.size=size;l.data.color=c;aim(l,(0,0,1))
bpy.ops.object.camera_add(location=(3.98,-8.12,7.31));scene.camera=bpy.context.object
scene.camera.data.lens=62;aim(scene.camera,(0,0,1.01))
scene.render.filepath='//chase.png'
scene.render.use_stamp_filename=False
scene.render.use_stamp_date=False
bpy.context.preferences.filepaths.save_version=0
bpy.ops.wm.save_as_mainfile(filepath=str(root/'art/Dustline.blend'),compress=True)
bpy.ops.render.render(write_still=True)
