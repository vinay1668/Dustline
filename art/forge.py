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
paint=mat('Solar enamel','ffb313',.39,.28,1)
ink=mat('Graphite','1b202b',.43)
steel=mat('Blued steel','526074',.68,.32,3)
rim=mat('Alloy','acb5ba',.8,.29,3)
dark=mat('Recess','090e18',.19)
tyre=mat('Rubber','24252c',0,.74,4)
tread=mat('Tread','313139',0,.84,4)
white=mat('Ceramic','fff0d2')
glass=mat('Polarized','126681',.62,.13,5)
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
group('Rover')
hull('Carbon keel',ink,[(.25,.77,-1.59,1.69,.24),(.69,1.02,-1.99,2.03,.24),(1.08,1.01,-1.95,2.13,.34)])
hull('Beltline',paint,[(.71,.87,-1.93,2.06,.22),(1.12,1.22,-2.09,2.12,.31),(1.26,1.15,-1.94,1.96,.3)],.025)
hull('Rubber gasket',dark,[(1.23,1.1,-1.66,1.65,.31),(1.30,1.06,-1.62,1.61,.3)])
hull('Canopy',glass,[(1.28,1.035,-1.58,1.58,.3),(1.58,.795,-1.1,1.1,.27)])
hull('Window seals',ink,[(1.56,.85,-1.19,1.19,.29),(1.62,.82,-1.15,1.15,.29)])
hull('Roof plate',paint,[(1.615,.86,-1.18,1.18,.27),(1.7,.78,-1.09,1.09,.25)])
for k in (-1,1):
    # Flared mudguards, inset running lights and divided glass.
    for j,y in enumerate([-1.24,0,1.24]):
        block(ink,k*1.126,y,1.068,.53,1.223,.104,.032)
        block(paint,k*1.124,y,1.179,.536,1.2,.205,.056)
        block(steel,k*1.36,y,1.136,.08,.79,.085,.018)
        for t in [-1,1]:rod(ink,(1.26*k,y+.441*t,1.28),(1.26*k,y+.441*t,1.302),.043,6)
    for j in range(6):
        block(ink,k*1.11,-1.55+j*.102,1.287,.32,.064,.027,rot=(0,0,-k*.18))
        block(steel,k*1.114,-1.58+j*.102,1.299,.32,.024,.022,rot=(0,0,-k*.18))
    for s in (-1,1):
        rod(ink,(k*.714,1.56*s,1.3),(k*.54,1.12*s,1.59),.052,6)
        block(white,k*.205,s*1.808,1.267,.143,.296,.014)
        block(white,k*.205,s*.885,1.705,.143,.37,.013)
    block(ink,k*.928,0,1.423,.066,.15,.366,rot=(0,-k*.68,0))
    block(ink,k*.75,-2.008,.995,.631,.174,.241,.055)
    block(red,k*.754,-2.101,1.014,.454,.054,.082,.021)
    block(red,k*.892,-2.101,.932,.167,.047,.038)
    block(ink,k*.714,2.02,1.06,.564,.163,.228,.047)
    block(led,k*.714,2.11,1.07,.432,.064,.088,.023)
    block(ink,k*.963,-1.834,.673,.52,.328,.228,.042)
    for x in (.516,.793):
        rod(steel,(k*x,-1.862,.632),(k*x,-2.149,.632),.154,12,.128)
        rod(rim,(k*x,-2.129,.632),(k*x,-2.169,.632),.136,12)
        rod(dark,(k*x,-2.17,.632),(k*x,-2.176,.632),.105,12)
    block(ink,k*.665,-.91,1.72,.14,.23,.12,.024)
    rod(steel,(k*.68,-.97,1.73),(k*.76,-1.33,2.49),.016,6,.01)
    block(ink,k*.923,1.06,1.566,.27,.168,.135,.037)
    block(glass,k*.923,.971,1.566,.213,.013,.082)
block(steel,0,-1.944,.434,1.67,.218,.186,.043)
block(ink,0,-2.06,.916,.904,.176,.46,.059)
for j in range(5):block(steel,0,-2.157,.783+j*.071,.727,.042,.029)
for j in range(3): block(ink,(j-1)*.28,-2.035,.553,.061,.237,.24,.019)
rod(ink,(0,0,1.67),(0,0,1.79),.695,20)
rod(steel,(0,0,1.77),(0,0,1.83),.635,20)
hull('Turret',paint,[(1.798,.774,-.754,.76,.211),(2.033,.784,-.723,.7,.242),(2.15,.593,-.584,.571,.205)],.031)
block(ink,0,-.737,1.940,.875,.078,.142,.024)
block(led,0,-.785,1.946,.633,.023,.045)
rod(ink,(0,0,2.148),(0,0,2.19),.41,16)
rod(steel,(0,0,2.19),(0,0,2.212),.372,16)
rod(paint,(0,0,2.21),(0,0,2.235),.309,16)
for j in range(3):block(ink,0,j*.097-.097,2.238,.38,.044,.019)
for k in (-1,1):
    block(ink,k*.57,-.048,2.142,.109,.48,.061,.022)
    block(white,k*.41,.349,2.158,.098,.269,.014)
group('Barrel')
for a,b,r,m in [(.42,.94,.178,ink),(.94,1.02,.186,paint),(1.02,1.88,.113,steel),(1.84,2.29,.156,ink),(2.16,2.23,.163,paint),(2.291,2.297,.119,dark)]:
    rod(m,(0,a,1.964),(0,b,1.964),r,12)
for j in range(4):rod(rim,(0,1.1+j*.13,1.964),(0,1.135+j*.13,1.964),.124,10)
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
rod(orange,(0,-1.75,1.94),(0,1.34,1.94),.88,16)
for y in (-1.67,-.86,.39,1.19):rod(white,(0,y,1.94),(0,y+.13,1.94),.91,16)
rod(steel,(0,-1.751,1.94),(0,-1.813,1.94),.642,16)
rod(orange,(0,-1.814,1.94),(0,-1.825,1.94),.51,16)
block(white,0,-1.832,1.94,.48,.023,.48,rot=(0,pi/4,0))
rod(ink,(0,0,2.817),(0,0,2.94),.31)
# Smaller convoy bodies share the wheel/weapon mounting frame.
group('Raider')
hull('Lower frame',ink,[(.29,.77,-1.74,1.88,.37),(1.07,1.12,-2.09,2.05,.32)],0)
hull('Armor',paint,[(.86,1.12,-1.95,2.03,.28),(1.22,1.19,-1.87,1.98,.34),(1.34,1.02,-1.72,1.76,.26)],0)
hull('Armored glass',glass,[(1.331,1,-1.43,1.53,.31),(1.71,.76,-.93,.93,.19)],0)
hull('Cab',paint,[(1.69,.8,-1,1,.23),(1.76,.73,-.92,.92,.18)],0)
for k in (-1,1):
    for j in (-1,0,1):
        rod(tyre,(k*.84,j*1.24,.504),(k*1.36,j*1.24,.504),.509,10)
        rod(steel,(k*1.36,j*1.24,.504),(k*1.38,j*1.24,.504),.28,8)
    block(ink,k*1.165,0,1.089,.42,3.54,.15)
    block(paint,k*1.165,0,1.181,.4,3.5,.115)
    block(ink,k*.787,1.912,1.133,.52,.28,.236)
    block(red,k*.787,2.057,1.146,.45,.03,.111)
    block(ink,k*.29,1.746,1.343,.13,.38,.022)
    block(ink,k*.41,-.14,1.773,.23,1.33,.041)
block(ink,0,2.035,.915,1.088,.129,.53)
for j in range(4):block(steel,0,2.112,.74+j*.102,.894,.057,.041)
group('Mantlet')
hull('Mortar',paint,[(1.73,.755,-.85,.79,.27),(2.19,.601,-.612,.544,.24)],.021)
rod(steel,(0,0,2.19),(0,0,2.25),.38,12)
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
resume('Rover')
for k in (-1,1):
    # Spaced armor, recessed latches, tow eyes, warning stripes and C rails
    for j in range(4):
        y=-.69+j*.4
        block(steel,k*1.217,y,1.298,.156,.34,.044,.008)
        for end in (-1,1):
            rod(rim,(k*1.217,y+end*.128,1.317),(k*1.217,y+end*.128,1.334),.029,6)
    for i in range(3):
        block(ink,k*(.52+i*.118),-1.803,1.27,.057,.215,.015,rot=(0,0,k*.49))
    for t in (-1,1):
        rod(steel,(.42*k,-.53*t,2.094),(.42*k,-.53*t,2.233),.023,7)
    rod(steel,(.42*k,-.53,2.233),(.42*k,.53,2.233),.021,8)
    block(steel,k*.565,-1.987,.432,.172,.21,.137,.021)
    rod(bronze,(k*.565,-2.08,.446),(k*.565,-2.22,.446),.051,8)
    block(ink,k*.967,-.026,1.39,.128,.98,.08,.013)
    for j in range(5):
        block(steel,k*.57,-.344+j*.17,2.172,.138,.085,.025,.009)
block(ink,0,-.378,2.201,.447,.119,.078,.018)
for j in range(3):
    block(white,-.121+j*.121,-.379,2.244,.064,.052,.014)
# The amber runners keep the player silhouette distinct in dark regions.
resume('Raider')
for k in (-1,1):
    block(steel,k*.909,1.55,1.328,.18,.39,.074)
    block(ink,k*.72,2.023,.641,.525,.14,.154)
    block(rim,k*.702,2.1,.655,.265,.043,.067)
    rod(steel,(k*.68,.57,1.725),(k*.68,.95,1.31),.055,6)
    for j in range(4):
        block(steel,k*1.19,-1.29+j*.815,1.256,.349,.667,.062)
    block(steel,k*.583,-.271,1.803,.14,1.14,.086)
block(ink,0,1.628,1.371,1.014,.253,.076)
for j in range(6):block(steel,0,1.541+j*.034,1.415,.83,.014,.021)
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
block(paint,0,-.452,1.841,1.89,2.771,1.262,.113)
block(ink,0,-.4,2.473,1.71,2.463,.093)
for k in (-1,1):
    block(steel,.833*k,-.462,2.53,.074,2.42,.123)
    for j in range(3):
        block(canvas,.952*k,-1.294+j*.813,1.862,.145,.619,.65)
    block(hazard,.432*k,-.468,2.543,.171,2.019,.054)
    block(hazard,k*.424,.947,1.987,.208,.065,.661)
    block(red,k*.69,1.011,2.321,.183,.097,.144)
rod(steel,(0,-.425,2.526),(0,-.425,2.64),.34,10)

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
for name in ['Raider','Mantlet','Tanker','Drone','Pods','Tracks','Infantry','Boot','Carrier']:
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
