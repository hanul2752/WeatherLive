import numpy as np,sys
gx,gy=np.meshgrid(np.linspace(0,400,21),np.linspace(0,867,41)); G=np.stack([gx.ravel(),gy.ravel()],1)
def emp(p): 
    if len(p)==0: return 1.0
    return (np.sqrt(((G[:,None]-p[None])**2).sum(2)).min(1)>150).mean()
r=np.random.default_rng(1)
print('random 10 uniform: empty share %.1f%%'%(100*np.mean([emp(np.c_[r.uniform(0,400,10),r.uniform(0,867,10)]) for _ in range(300)])))
for S in sys.argv[1:]:
  for kind in ('leaves','petals'):
    a=np.genfromtxt(S+'/'+kind+'.csv',delimiter=',',skip_header=1)
    e=[]
    for t in np.unique(a[:,0])[300::15]:
        p=a[a[:,0]==t][:,2:4]; e.append(emp(p))
    e=np.array(e); print(S.split('/')[-1],kind,'empty share (>150 from any) mean %.1f%%  p90 %.1f%%'%(100*e.mean(),100*np.percentile(e,90)))
