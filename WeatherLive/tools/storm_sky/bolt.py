"""Lightning drawn the way a real channel grows: a leader feels its way down in short uneven steps; thin side leaders leave it,
fork and die out. Coordinates: pictures 588 wide."""
import numpy as np,math
from PIL import Image,ImageDraw
from scipy.ndimage import gaussian_filter as gf
def walk(r,p,ang,length,drift,rough,pull):
    """uneven steps; the heading wanders a little and is drawn back to its aim, so it is jagged close up and calm from afar"""
    P=[p];a=ang;aim=ang;s=0
    while s<length:
        l=float(np.clip(r.lognormal(1.25,.55),1.2,11));aim+=r.normal()*drift*math.sqrt(l);aim+=(pull-aim)*.012*l;a=aim+r.normal()*rough
        x,y=P[-1];P.append((x+math.sin(a)*l,y+math.cos(a)*l));s+=l
    return P
class Bolt:
    def __init__(s,seed,x,y,length=900,lean=0.,width=2.6,n=9,first=.10,pull=None):
        r=np.random.default_rng(seed);s.seg=[];s.width=width;pull=lean if pull is None else pull
        def add(P,t0,w0,w1,lv,rate):
            t=t0;N=len(P)
            for k in range(N-1):
                (x0,y0),(x1,y1)=P[k],P[k+1];l=math.hypot(x1-x0,y1-y0);f=k/N
                s.seg.append((x0,y0,x1,y1,t,(w0+(w1-w0)*f)*(.82+.36*r.random() if lv else .85+.22*math.sin(k*.09+seed)**2),lv,1-(.75*f if lv else 0.)));t+=l*rate
            return t
        T=walk(r,(x,y),lean+.1,length,.045,.52,pull);s.end=add(T,0.,1.,.92,0,1.);s.path=T;at=np.sort(r.uniform(first,.80,n))
        for q in at:
            k=int(q*len(T));side=r.choice((-1,1));L=float(r.uniform(.12,.42))*length*(1.15-q);a=pull+side*r.uniform(.45,1.05)
            B=walk(r,T[k],a,L,.05,.55,pull+side*r.uniform(.15,.75));tk=sum(math.hypot(T[i+1][0]-T[i][0],T[i+1][1]-T[i][1]) for i in range(k));add(B,tk,r.uniform(.24,.42),.10,1,1.25)
            for _ in range(int(r.integers(1,4))):
                m=int(r.uniform(.15,.8)*len(B));C=walk(r,B[m],a+r.choice((-1,1))*r.uniform(.35,.8),L*r.uniform(.12,.4),.06,.6,pull+side*.5);add(C,tk+m*4.5*1.25,.15,.06,2,1.3)
    def draw(s,W,H,scale,grown=1.,power=1.,rest=1.):
        """grown 0..1: how far the leader has come. rest: how much of the side leaders still glows. returns light (H,W,3)"""
        S=3 if scale<=1 else 2;k=scale*S;im=Image.new('F',(int(W*S),int(H*S)));d=ImageDraw.Draw(im);t=grown*s.end
        for x0,y0,x1,y1,t0,w,lv,b in sorted(s.seg,key=lambda q:-q[6]):
            if t0>t:continue
            v=(1. if lv==0 else (.62 if lv==1 else .38)*b*rest);ww=s.width*w*k;d.line((x0*k,y0*k,x1*k,y1*k),fill=v,width=max(1,int(ww+.5)))
            if ww>3:q=ww/2-.3;d.ellipse((x1*k-q,y1*k-q,x1*k+q,y1*k+q),fill=v)
        a=np.asarray(im.resize((W,H),Image.BOX),np.float32);g=scale
        def blur(a,x):
            f=max(1,int(x/3));h,w=a.shape;q=np.asarray(Image.fromarray(a).resize((w//f,h//f),Image.BOX));return np.asarray(Image.fromarray(gf(q,x/f)).resize((w,h),Image.BICUBIC))
        o=a[...,None]*np.array([3.6,3.7,4.0])+blur(a,1.3*g)[...,None]*np.array([.9,1.05,1.5])+blur(a,5*g)[...,None]*np.array([.8,1.,1.7])+blur(a,20*g)[...,None]*np.array([.7,.95,1.7])+blur(a,60*g)[...,None]*np.array([.55,.8,1.45])
        return (o*power).astype(np.float32)
