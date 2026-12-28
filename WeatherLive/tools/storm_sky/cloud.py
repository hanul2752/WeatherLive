"""The storm sky as one body of vapour (drawn; no photographs): density only, no outlines. The vapour comes from steam.py.
Light falls from above and behind and soaks through: thin places glow, thick places stay dark. The body draws away from us."""
import numpy as np,math,time,sys
from numba import njit,prange
from noise import tex
# ① the look: size, cover, vapour, detail, opacity, light loss, large masses, base height, haze
P0=[.42,-.05,.75,.22,14.,4.,.55,.22,.22]
NEAR,FAR,LOW=.9,3.9,.52
# ② density and light
@njit(fastmath=True,cache=True,inline='always')
def dens(T,x,y,z,zc,P,det):
    f=P[0];g=tex(T[1],x*f*.36,y*f*.42+.2,z*f*.36);m=P[1]+P[6]*g
    p=.82*x+.57*z;r=.82*z-.57*x;s=.45*x-.89*z;w=.45*z+.89*x      # turned, so that no line of sight runs along the grid of the vapour
    if m>.30:m=.30+(m-.30)*.22                     # a thick body stays loose enough inside for its billows to show
    d=m+P[2]*tex(T[0],p*f,y*f,r*f)
    if det:d+=P[3]*(tex(T[3],s*f*2.6+.3,y*f*2.6,w*f*2.6)+.42*tex(T[0],s*f*6.7,y*f*6.7+.6,w*f*6.7))/(1+.25*max(0.,zc-1.8)**2)
    b=y-P[7]+.16*g;return d-4.*max(0.,.12-b)-2.4*max(0.,NEAR+.5-zc)-1.1*max(0.,min(zc,FAR+.1)-2.5)
@njit(parallel=True,fastmath=True,cache=True)
def render(T,w,h,fov,vy,go,P,zb,lamps):
    """zb: how far away the lightning is. lamps: points of it (x,y,z,strength,reach).
    out: daylight in the cloud, what shows through, what shows through in front of the lightning, cloud lit by the lightning"""
    out=np.zeros((4,h,w),np.float32);nl=lamps.shape[0];gx,gy,gz=go[0],go[1],go[2]      # how far the whole sky has moved
    for j in prange(h):
        for i in range(w):
            u=((i+.5)/w-.5)*fov;v=(vy-(j+.5)/w)*fov
            if v<0:out[1:3,j,i]=1.;continue
            ju=.06711056*i+.00583715*j;ju=52.9829189*(ju-math.floor(ju));ju-=math.floor(ju)
            q=math.sqrt(1+u*u+v*v);tr=1.;lum=0.;E=0.;c0=.3;tb=-1.;z=max(NEAR,(P[7]-.4)/max(v,1e-3))+ju*.05
            while z<FAR:
                if z>zb and tb<0:tb=tr
                x=u*z;y=v*z;d=dens(T,x-gx,y-gy,z-gz,z,P,1)
                e0=LOW-v                                        # no floor and no straight underside: the bodies end where their own vapour thins out
                if e0>-.5:d-=3.4*max(0.,e0+.20*tex(T[1],(x-gx)*.42+.3,(y-gy)*.42,(z-gz)*.42)+.05*tex(T[0],(x-gx)*.9,(y-gy)*.9,(z-gz)*.9))
                if v<.62:d-=9.*max(0.,.27-v+.15*tex(T[2],(x-gx)*.5,(y-gy)*.3,(z-gz)*.5)+.05*tex(T[0],(x-gx)*.9+.5,(y-gy)*.9,(z-gz)*.9))      # rags hang to different depths
                st=min(.045,.014+max(0.,-d-.05)*.06)*(.5+.4*z)
                if d>0:
                    d=min(d*d/(d+.25),1.8);a=1-math.exp(-d*P[4]*st*q);od=0.;l=0.
                    if tr*a>.004:                                # (a trace of haze keeps the light of the step before)
                        for k in range(5):
                            s=.05*(k+1);l+=s;od+=s*max(0.,min(1.8,dens(T,x-gx,y-gy+l*.88,z-gz+l*.45,min(z+2,2.4),P,k<3)))
                        c0=.70*math.exp(-od*P[5])+.30*math.exp(-od*P[5]*.25)
                    c=c0
                    hz=1-math.exp(-(z-NEAR)*P[8]);c=c*(1-hz)+.40*hz      # far cloud pales into the air
                    lum+=tr*a*c
                    for m in range(nl):
                        dx=lamps[m,0]-x;dy=lamps[m,1]-y;dz=lamps[m,2]-z;r=math.sqrt(dx*dx+dy*dy+dz*dz)+1e-3;R=lamps[m,4]
                        if r<3.2*R:
                            od=0.;e=min(r,.45)
                            for k in range(3):
                                s=e*(k+.6)/3/r;od+=max(0.,min(1.8,dens(T,x-gx+dx*s,y-gy+dy*s,z-gz+dz*s,min(z+2,2.4),P,0)))*e/3
                            E+=tr*a*lamps[m,3]*math.exp(-r/R)/(1.+(r/(.35*R))**2)*(.85*math.exp(-od*P[5]*1.1)+.15*math.exp(-od*P[5]*.2))
                    tr*=1-a
                    if tr<.01:break
                z+=st
            out[0,j,i]=lum;out[1,j,i]=tr;out[2,j,i]=tr if tb<0 else tb;out[3,j,i]=E
    return out
