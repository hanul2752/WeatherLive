import numpy as np,sys
for S in sys.argv[1:]:
  for kind in ('leaves','petals'):
    a=np.genfromtxt(S+'/'+kind+'.csv',delimiter=',',skip_header=1)
    r=[];ang=[]
    for i in range(12):
        d=a[a[:,1]==i]; g=d[:,6]
        for gen in np.unique(g)[1:-1]:
            e=d[g==gen]; e=e[(e[:,2]>-20)&(e[:,2]<420)&(e[:,3]>-20)&(e[:,3]<887)]
            if len(e)<90: continue
            st=np.diff(e[:,2]); dx=st[np.abs(st)<50].sum(); dy=e[-1,3]-e[0,3]
            r.append(dx>0); ang.append(np.degrees(np.arctan2(dx,dy)))
    print(S.split('/')[-1],kind,'visible>=3s:',len(r),'right %.0f%%'%(100*np.mean(r)),'path angle p10/50/90',np.round(np.percentile(ang,[10,50,90])))
