"""Smooth noise boxes whose sides join, and how to read a box between its points."""
import numpy as np,math
from numba import njit
N=128
def volumes():
    """boxes 1 and 2: the large, slow shapes of the sky. Boxes 0 and 3 hold the vapour and are filled for every moment (sky.vapour)"""
    k=np.fft.fftfreq(N)*N;K=np.sqrt(k[:,None,None]**2+k[None,:,None]**2+k[None,None,:]**2);K[0,0,0]=1
    def g(s,lo,hi,p):
        f=np.fft.fftn(np.random.default_rng(s).normal(size=(N,)*3));n=np.fft.ifftn(f*K**p*(K>=lo)*(K<=hi)).real;return (n/n.std()).astype(np.float32)
    z=np.zeros((N,)*3,np.float32);return np.stack([z,g(2,1,5,-2.5),g(3,1,5,-2.5),z])
@njit(fastmath=True,cache=True,inline='always')
def tex(T,x,y,z):
    x=x*N;y=y*N;z=z*N;fx=math.floor(x);fy=math.floor(y);fz=math.floor(z);tx=x-fx;ty=y-fy;tz=z-fz
    x0=int(fx)&127;y0=int(fy)&127;z0=int(fz)&127;x1=(x0+1)&127;y1=(y0+1)&127;z1=(z0+1)&127
    a=(T[z0,y0,x0]*(1-tx)+T[z0,y0,x1]*tx)*(1-ty)+(T[z0,y1,x0]*(1-tx)+T[z0,y1,x1]*tx)*ty
    b=(T[z1,y0,x0]*(1-tx)+T[z1,y0,x1]*tx)*(1-ty)+(T[z1,y1,x0]*(1-tx)+T[z1,y1,x1]*tx)*ty
    return a*(1-tz)+b*tz
