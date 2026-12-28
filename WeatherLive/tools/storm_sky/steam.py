"""Rising vapour, worked out from its physics: warm moist air is lighter, rises, rolls up and mixes (buoyant incompressible
flow in a box whose sides join, so that the box can be repeated without a seam). Saves the vapour as it changes."""
import numpy as np,math,sys,time,scipy.fft as F
from numba import njit,prange
@njit(parallel=True,fastmath=True,cache=True)
def back(A,U,V,W,dt,cubic):
    n=A.shape[0];o=np.empty_like(A);m=n-1
    for k in prange(n):
        c=np.empty(4,np.float32);e=np.empty(4,np.float32);g=np.empty(4,np.float32)
        for j in range(n):
            for i in range(n):
                x=i-dt*U[k,j,i];y=j-dt*V[k,j,i];z=k-dt*W[k,j,i];fx=math.floor(x);fy=math.floor(y);fz=math.floor(z);tx=x-fx;ty=y-fy;tz=z-fz;x0=int(fx);y0=int(fy);z0=int(fz)
                if cubic:
                    for q,(w,s) in enumerate(((c,tx),(e,ty),(g,tz))):
                        w[0]=s*(-.5+s*(1-.5*s));w[1]=1+s*s*(-2.5+1.5*s);w[2]=s*(.5+s*(2-1.5*s));w[3]=s*s*(-.5+.5*s)
                    v=0.;lo=1e9;hi=-1e9
                    for a in range(4):
                        for b in range(4):
                            r=0.
                            for d in range(4):
                                t=A[(z0+a-1)%n,(y0+b-1)%n,(x0+d-1)%n];r+=t*c[d]
                                if 0<a<3 and 0<b<3 and 0<d<3:lo=min(lo,t);hi=max(hi,t)
                            v+=r*e[b]*g[a]
                    o[k,j,i]=min(hi,max(lo,v))
                else:
                    x0%=n;y0%=n;z0%=n;x1=(x0+1)%n;y1=(y0+1)%n;z1=(z0+1)%n
                    a=(A[z0,y0,x0]*(1-tx)+A[z0,y0,x1]*tx)*(1-ty)+(A[z0,y1,x0]*(1-tx)+A[z0,y1,x1]*tx)*ty
                    b=(A[z1,y0,x0]*(1-tx)+A[z1,y0,x1]*tx)*(1-ty)+(A[z1,y1,x0]*(1-tx)+A[z1,y1,x1]*tx)*ty;o[k,j,i]=a*(1-tz)+b*tz
    return o
def run(n,steps,seed=3,every=0,dt=1.,out='steam',half=9**9):
    f=np.fft.fftfreq(n)*n;kz,ky,kx=np.meshgrid(f,f,np.arange(n//2+1),indexing='ij');kz,ky,kx=[a.astype(np.float32) for a in(kz,ky,kx)];K2=kx*kx+ky*ky+kz*kz;K2[0,0,0]=1;K=np.sqrt(K2)
    r=np.random.default_rng(seed);fw=lambda a:F.rfftn(a,workers=4);iv=lambda a:F.irfftn(a,(n,)*3,workers=4).astype(np.float32)
    N=lambda p,lo,hi:(lambda a:(a/a.std()).astype(np.float32))(iv(fw(r.normal(size=(n,)*3).astype(np.float32))*K**p*(K>=lo)*(K<=hi)))
    c=N(-2.6,1.5,24);U,V,W=[N(-3.,1.5,8)*.5*n/128 for _ in range(3)]                                       # y (V) points up
    drag=np.where(K<2.5,.05,.004);t0=time.time();fr=[]
    for s in range(steps):
        if s>=half:dt=.35
        U,V,W,c=back(U,U,V,W,dt,0),back(V,U,V,W,dt,0),back(W,U,V,W,dt,0),back(c,U,V,W,dt,1)
        c=c+dt*.030*(128/n)*V;c-=c.mean();c*=min(1.,1.0/c.std())                         # moist air below, drier above: rising air is always the moister
        V=V+dt*.055*(n/128)*c;a,b,d=fw(U),fw(V),fw(W);p=(kx*a+ky*b+kz*d)/K2;q=1-drag*dt;U,V,W=iv((a-kx*p)*q),iv((b-ky*p)*q),iv((d-kz*p)*q)
        if s>=half:fr.append((np.clip(c/8+.5,0,1)*255).astype(np.uint8))
        if s%40==0:print(s,'speed',round(float(V.std()),2),'max',round(float(abs(V).max()),1),round(time.time()-t0,1),flush=True)
    np.save(out+'.npy',c)
    if fr:np.save(out+'_t.npy',np.stack(fr))
    return c
if __name__=='__main__':
    n=int(sys.argv[1]);c=run(n,int(sys.argv[2]))
    from PIL import Image
    im=lambda a:(np.clip(a/6+.5,0,1)*255).astype('uint8')[::-1]
    Image.fromarray(np.concatenate([im(c[n//2]),im(c[:,:,n//3].T),im(c.mean(0)*2.5)],1)).resize((n*9,n*3)).save('s.png')
