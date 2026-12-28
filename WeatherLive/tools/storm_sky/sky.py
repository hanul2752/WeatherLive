"""The storm sky of the app, drawn from start to end by calculation (no photographs).
1. python3 sky.py vapour          the rising vapour, about 2 min -> roll_t.npy
2. python3 sky.py draw            the clouds, about 15 min -> k5/
3. python3 sky.py pack <assets/storm>
Needs numpy, scipy, numba, pillow. To try values quickly, draw a few frames only: python3 sky.py draw 0 60 120
Frames NNN.webp (upper half = colour, lower half = cover) loop without a seam (the last FOLD seconds melt into what came before the first);
sSK.webp: upper half = the cloud lit by strike S (K tenths of a second on), lower half = how much cloud hangs in front of it.
Strikes are named again in StormSky.Strike: pack prints their start, place and lean."""
import sys,os,time,numpy as np
from cloud import *;from noise import volumes;from puffs import puffs;from bolt import Bolt;from PIL import Image;from scipy.ndimage import gaussian_filter as gf
# ① measures ------------------------------------------------------------------------------------------------------
W=588                                                    # places are given on a picture this wide
FOV=1.28;VY=.12/FOV+382/588                              # the clouds fill the top 382 rows of 430
WAY=(.72,.32,.62);GO0,SPEED,ROLL=3.,.13,9.               # the way the sky moves, seen from seven o'clock; how fast; how fast the vapour rolls
#      start seed  x    y   lean  depth power length(None: far, only light) reach lasts;  x, y, depth: found with a search for the thick of a cloud at that moment
ACTS=((1.0, 11, 204, 170, 0.1, 1.85, 1.0, 1500, 0.31, 0.85),
      (4.3, 40, 436, 106, 0.0, 2.2, 1.6, None, 0.38, 0.55),
      (6.9, 4, 344, 152, -0.08, 1.6, 1.0, 1500, 0.31, 0.8),
      (10.2, 41, 124, 150, 0.0, 2.5, 1.5, None, 0.38, 0.6),
      (15.6, 23, 338, 142, -0.12, 1.2, 1.05, 1500, 0.31, 0.85),
      (18.9, 42, 164, 160, 0.0, 1.9, 1.7, None, 0.4, 0.55),
      (21.2, 7, 294, 168, 0.16, 2.1, 1.0, 1500, 0.31, 0.8),
      (24.8, 43, 404, 142, 0.0, 1.9, 1.6, None, 0.38, 0.55),
      (27.6, 31, 254, 140, -0.05, 1.2, 1.0, 1500, 0.31, 0.85))
ss=lambda a,b,x:(lambda t:t*t*(3-2*t))(np.clip((x-a)/(b-a),0,1))
def env(u,lasts,far):
    """one strike: the leader comes down, the return stroke flares, then it only dies away (no second flash)"""
    g=float(ss(0,.16 if not far else .07,u));return g*np.exp(-max(0.,u-.20)/(lasts*.30)) if u<lasts*2 else 0.
def act(t):
    for a in ACTS:
        if -.04<=t-a[0]<a[9]*2:return a
    return None
B={a[0]:Bolt(a[1],a[2],a[3],a[7] or 260,a[4] if a[7] else .3,3.,n=9 if (a[7] or 0)>400 else 4) for a in ACTS}
def lamps(a):
    b=B[a[0]];p=[q for q in b.path if q[1]<470 and 0<q[0]<W];p=p[::max(1,len(p)//5)][:6]
    return np.array([[(x/W-.5)*FOV*a[5],(VY-y/W)*FOV*a[5],a[5],a[6]*(1. if i<4 else .6),a[8]] for i,(x,y) in enumerate(p)],np.float32)
P=np.array(P0,np.float32);P[3]=.22;P[5]=6.5;P[2]=.65;P[1]=.3;P[6]=1.2;P[7]=-9.
PUFF=.9                # how full and round the billows are
T0=[None,None]
def vapour(t):
    """the vapour volumes at time t"""
    if T0[0] is None:T0[0]=np.load('roll_t.npy',mmap_mode='r');T0[1]=volumes()
    C,T=T0;g=lambda i:C[min(i,len(C)-1)].astype(np.float32)/255*8-4;q=t*ROLL;i=int(q);c=g(i)*(1-q+i)+g(i+1)*(q-i);T[0]=(1-.45*PUFF)*c+PUFF*3.1*(puffs(t,c)-.24);T[3]=T[0].transpose(2,1,0)[:,:,::-1];return T
def way(t):return np.array([GO0+SPEED*t*q for q in WAY],np.float32)
TINT=np.array([.84,.98,1.14],np.float32);VIO=np.array([.80,.92,1.12],np.float32)
FW,FHH,RATE,LEN,FOLD=766,560,10,24,2;BEGIN=6.5333;SS=1.2
LIT=9                                        # frames of light kept for one strike (0.9 s)
STR=[a for a in ACTS if BEGIN<=a[0]<BEGIN+LEN]
# ② drawing
def draw(only=()):
    os.makedirs('k5',exist_ok=True);w,h=int(FW*SS),int(FHH*SS);t0=time.time()
    for n in only or range(-FOLD*RATE,LEN*RATE):
        p='k5/%04d.npy'%(n+100)
        if os.path.exists(p):continue
        t=BEGIN+n/RATE;T=vapour(t);a=next((a for a in STR if -.11<=t-a[0]<=LIT/RATE+.1),None)
        o=render(T,w,h,FOV,VY,way(t),P,a[5] if a else 9.,lamps(a) if a else np.zeros((0,5),np.float32))
        o=np.stack([np.asarray(Image.fromarray(gf(x,.5)).resize((FW,FHH),Image.LANCZOS)) for x in o]);o[1:3]=o[1:3].clip(0,1);np.save(p,o.clip(0).astype(np.float16))
        if n%20==0:print(n,round(time.time()-t0),flush=True)
def look(n):
    """colour (0..1) and cover of frame n, exactly as in the film"""
    o=np.load('k5/%04d.npy'%(n+100)).astype(np.float32);y=np.arange(FHH)[:,None]/FHH;al=(1-ss(.90,1.,y))*(1-o[1])
    c=o[0]/np.maximum(1-o[1],.04);c=np.clip((c-.12)/.54,0,1.3)**1.1;return o,((.022+.52*c)[...,None]*TINT).clip(0,1),al.astype(np.float32)
def pack(D):
    GAP=np.zeros((16,766,3)) # keeps the two halves from bleeding into each other when compressed
    os.makedirs(D,exist_ok=True);size=0
    for n in range(LEN*RATE):
        _,c,a=look(n);k=n-(LEN-FOLD)*RATE
        if k>=0:
            f=(k+1)/(FOLD*RATE+1);_,c2,a2=look(n-LEN*RATE);b=a*(1-f)+a2*f;c=(c*(a*(1-f))[...,None]+c2*(a2*f)[...,None])/np.maximum(b,1e-4)[...,None];a=b
        m=Image.fromarray((np.concatenate([c,GAP,np.repeat(a[...,None],3,2)]).clip(0,1)*255+.5).astype(np.uint8));p=D+'/%03d.webp'%n;m.save(p,quality=76,method=6);size+=os.path.getsize(p)
    print('frames MB',size/1e6);size=0;meta=[]
    for s,a in enumerate(STR):
        k0=int(np.floor((a[0]-BEGIN)*RATE+1e-3));meta.append((round((a[0]-BEGIN),3),a[2],a[3],int(a[7] is None),a[4]))
        for k in range(LIT+1):
            o,c,al=look(k0+k);e=o[3]*11.;e=e/(1+.42*e)*(.35+1.3*np.clip((o[0]-.10)/.5,0,1)**.7);L=(1-np.exp(-e[...,None]*VIO))*al[...,None];hide=(1-gf(o[2],1.).clip(0,1))*al
            m=Image.fromarray((np.concatenate([L,GAP,np.repeat(hide[...,None],3,2)]).clip(0,1)*255+.5).astype(np.uint8));p=D+'/s%d%d.webp'%(s,k);m.save(p,quality=70,method=4);size+=os.path.getsize(p)
    print('strikes MB',size/1e6);print(meta)
if __name__=='__main__':
    if sys.argv[1]=='vapour':
        import steam;steam.run(128,405,half=80,out='roll')
    elif sys.argv[1]=='draw':draw([int(q) for q in sys.argv[2:]])
    else:pack(sys.argv[2])
