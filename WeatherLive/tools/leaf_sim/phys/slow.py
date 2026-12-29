import numpy as np,sys
for S in sys.argv[1:]:
  for kind in ('leaves','petals'):
    a=np.genfromtxt(S+'/'+kind+'.csv',delimiter=',',skip_header=1)
    v=[]
    for i in range(12):
        d=a[a[:,1]==i]; g=d[:,6]
        for gen in np.unique(g)[1:-1]:
            e=d[g==gen]; e=e[(e[:,2]>-20)&(e[:,2]<420)&(e[:,3]>-20)&(e[:,3]<887)]
            if len(e)>=90 and e[-1,3]-e[0,3]>300: v.append(867*(e[-1,0]-e[0,0])/(e[-1,3]-e[0,3]))
    print(S.split('/')[-1],kind,'p50/p90/p99/max',np.round(np.percentile(v,[50,90,99,100]),1))
