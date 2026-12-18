"""Create seamless procedural surface maps. Requires numpy and Pillow."""
from pathlib import Path
import numpy as np
from PIL import Image,ImageDraw
import random,math
root=Path(__file__).resolve().parents[1]/'app/src/main/res/drawable-nodpi'
rng=np.random.default_rng(421)
random.seed(200)
N=1024
Y,X=np.mgrid[0:N,0:N]/N
def noise(n,m=None):
    m=m or n
    samples=rng.normal(size=(n,m))
    x,y=X*m,Y*n
    i,j=x.astype(int),y.astype(int)
    u,v=x-i,y-j
    u=u*u*(3-2*u);v=v*v*(3-2*v)
    return ((1-u)*samples[j,i]+u*samples[j,(i+1)%m])*(1-v)+((1-u)*samples[(j+1)%n,i]+u*samples[(j+1)%n,(i+1)%m])*v
def save(file,array):
    Image.fromarray(np.clip(array,0,255).astype(np.uint8)).save(root/file,quality=93,subsampling=0)
def rgb(v):return v[:,:,None]
wear=noise(7,46)*.24+noise(45,180)*.22+noise(15)*.38+noise(3,7)*.35
grain=noise(512)*8+noise(265)*5+noise(86)*4+noise(1024)*13
tarmac=83+wear*13+grain
dirt=noise(20)*.35+noise(75)*.19+noise(160)*.2+noise(4)*.85
# Paired tire ruts and patched seams, lane studs, faded yellow shoulder stripes.
x=(X-.5)*11
for lane in [-3.28,0,3.28]:
    for sign in [-1,1]:
        tarmac-=13*np.exp(-((x-lane-.93*sign-.08*np.sin(6.283*Y))/.307)**2)
base=rgb(tarmac)*[.90,.96,1.]
c=Image.new('L',(N,N));d=ImageDraw.Draw(c)
def crack(x,y,angle,length,w):
    for i in range(length):
        a=angle+random.uniform(-.86,.86)
        u=x+math.cos(a)*random.random()*11;v=y+math.sin(a)*random.random()*8
        d.line((x,y,u,v),random.randint(45,152),w)
        if w>1 and random.random()<.12:crack(u,v,angle+random.uniform(-1.4,1.4),random.randint(6,23),1)
        x,y=u,v
for i in range(31):crack(random.randrange(1024),random.randrange(1024),random.random()*6,random.randrange(16,84),random.choice([1,2,3]))
base*=1-rgb(np.asarray(c)/255)
paint=np.clip(.93+.088*dirt+grain*.008-.19*abs(wear),0,1)
for stripe,pigment in [((abs(abs(x)-1.645)<.062)&((Y*3)%1<.416),[241,239,215]),(abs(abs(x)-5.036)<.065,[248,185,64]),(abs(abs(x)-5.24)<.029,[250,193,64])]:
    opacity=rgb(paint*stripe)
    base=base*(1-opacity)+opacity*(pigment+rgb(grain*.67))
blend=rgb(np.clip((abs(x)-5.125)*2.8+.17*dirt+.013*grain,0,.98))
base=base*(1-blend)+blend*([173,124,83]+rgb(grain))
save('macadam.jpg',base)
# Ridge noise for sedimentary cliff faces.
v=Y+.014*noise(5,8)+.005*noise(24)+.002*noise(96)
tier=np.abs(np.sin(6.283*v*6))**.18
rough=abs(noise(8,46)+.59*noise(23,107)+.27*noise(100))
sed=16*noise(62,5)+11*noise(203,16)+7*noise(411,46)+13*dirt-rough*21+95*(tier-.7)
save('sandstone.jpg',rgb(sed+grain*.9)+[164,103,76])
# Store isotropic shoulder gravel and rock strata in a single mipmapped map.
# RGB details remain independent of the geometry, which supplies the layer lines.
stone=rgb(19*dirt-rough*11+grain*.86+7*noise(23,7)+8*noise(52,32))+[171,104,74]
save('sandstone.jpg',stone)
