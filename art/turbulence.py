"""Periodic multi-octave density and heat noise for the explosion shader."""
import numpy as np
from PIL import Image
from pathlib import Path
rng=np.random.default_rng(4371)
y,x=np.mgrid[:256,:256]/256
def channel():
    a=np.zeros_like(x)
    for i in range(7):
        n=4<<i
        field=rng.standard_normal((n,n))
        u=(x*n).astype(int);v=(y*n).astype(int)
        r=x*n-u;s=y*n-v
        r=r*r*(3-2*r);s=s*s*(3-2*s)
        a+=.68**i*((1-s)*((1-r)*field[v,u]+r*field[v,(u+1)%n])+s*((1-r)*field[(v+1)%n,u]+r*field[(v+1)%n,(u+1)%n]))
    return np.clip((a-a.mean())/a.std()*48+128,0,255).astype(np.uint8)
Image.fromarray(np.stack([channel(),channel(),channel()],axis=2)).save(Path(__file__).resolve().parents[1]/'app/src/main/res/drawable-nodpi/turbulence.png')
