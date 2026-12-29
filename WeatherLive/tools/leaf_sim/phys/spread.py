import numpy as np,sys
S=sys.argv[1]
gx,gy=np.meshgrid(np.linspace(0,400,21),np.linspace(0,867,41)); G=np.stack([gx.ravel(),gy.ravel()],1)
for kind in ('leaves','petals'):
    a=np.genfromtxt(S+'/'+kind+'.csv',delimiter=',',skip_header=1)
    T=np.unique(a[:,0]); gaps=[];cnt=[]
    for t in T[300::15]:
        p=a[a[:,0]==t][:,2:4]; p=p[(p[:,0]>-20)&(p[:,0]<420)&(p[:,1]>-20)&(p[:,1]<887)]
        cnt.append(len(p))
        if len(p)==0: gaps.append(999);continue
        d=np.sqrt(((G[:,None,:]-p[None])**2).sum(2)).min(1); gaps.append(d.max())
    gaps=np.array(gaps)
    # drift: per fall
    right=[];ang=[]
    for i in range(12):
        d=a[a[:,1]==i]; g=d[:,6]
        for gen in np.unique(g)[1:-1]:
            e=d[(g==gen)]
            dx=np.sum(np.diff(e[:,2])[np.abs(np.diff(e[:,2]))<50]); dy=e[-1,3]-e[0,3]
            right.append(dx>0); ang.append(np.degrees(np.arctan2(dx,dy)))
    print(kind,'in view med %.0f'%np.median(cnt),'biggest empty radius p50/p90/max',np.round(np.percentile(gaps,[50,90,100])),'| drift right %.0f%%, path angle from vertical p10/50/90'%(100*np.mean(right)),np.round(np.percentile(ang,[10,50,90])))
