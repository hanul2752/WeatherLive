"""Thermals: parcels of warm vapour that rise, swell as they take in air, bud smaller heads all over and melt away again.
Fills one repeatable box; steam (the flow of steam.py) bends every head, so that none is a round ball."""
import numpy as np,math
from numba import njit,prange
N=128;NB,NC=70,16
r=np.random.default_rng(12);SEED=r.random((NB,8)).astype(np.float32);u=r.normal(size=(NB,NC,3));u[...,1]=np.abs(u[...,1])*.9-.25;u/=np.linalg.norm(u,axis=2,keepdims=True);DIR=u.astype(np.float32);CH=r.random((NB,NC,3)).astype(np.float32)
LIFE=7.                                                    # seconds a thermal lives
def balls(t):
    o=[]
    for b in range(NB):
        q=t/(LIFE*(.8+.5*SEED[b,3]))+SEED[b,4];g=math.floor(q);a=q-g;h=np.modf(SEED[b,:3]*(1+g*7.31)+g*.377)[0]      # each new life starts elsewhere
        R=(.085+.085*SEED[b,5])*N*(.42+.75*math.sqrt(a));s=math.sin(math.pi*min(1,a*1.02))**.8;x,y,z=h*N;y+=a*.17*N
        o.append((x,y,z,R,s))
        for c in range(NC):
            ph=(a*2.2+CH[b,c,0])%1.;d=DIR[b,c];e=R*(.62+.40*ph);rr=R*(.26+.30*CH[b,c,1])*(.45+.75*math.sqrt(ph))
            o.append((x+d[0]*e,y+d[1]*e,z+d[2]*e,rr,s*math.sin(math.pi*ph)**.6))
    return np.array(o,np.float32)
@njit(parallel=True,fastmath=True,cache=True)
def fill(B,S):
    n=128;o=np.zeros((n,n,n),np.float32)
    for k in prange(n):
        for m in range(B.shape[0]):
            x,y,z,r,s=B[m];dz=k-z;dz-=n*round(dz/n);R=r*1.35
            if abs(dz)>R or s<.02:continue
            for j in range(int(y-R),int(y+R)+2):
                dy=j-y;e=R*R-dz*dz-dy*dy
                if e<=0:continue
                w=math.sqrt(e)
                for i in range(int(x-w),int(x+w)+2):
                    dx=i-x;c=S[k,j%n,i%n];d=(dx*dx+dy*dy+dz*dz)/(r*r)*(1.-.28*max(-1.6,min(1.6,c)));v=1.-d
                    if v>0:
                        v=s*v*(2-v)*(.35+.65*min(1.,r/16.));q=o[k,j%n,i%n];h=.12;f=max(0.,h-abs(q-v))/h;o[k,j%n,i%n]=max(q,v)+f*f*h*.25
    return o
def puffs(t,S):return fill(balls(t),S)
