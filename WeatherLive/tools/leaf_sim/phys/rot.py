import numpy as np,sys
S=sys.argv[1]
for kind in ('leaves','petals'):
    a=np.genfromtxt(S+'/'+kind+'.csv',delimiter=',',skip_header=1)
    net=[];swing=[];dx=[];flip=[]
    for i in range(12):
        d=a[a[:,1]==i]; g=d[:,6]
        for gen in np.unique(g)[1:-1]:
            m=(g==gen)&(d[:,3]>=0)&(d[:,3]<=867); e=d[m]
            if len(e)<30: continue
            ang=np.unwrap(np.radians(e[:,4]))
            net.append(abs(ang[-1]-ang[0])/(2*np.pi)); swing.append(np.degrees(np.std(ang)))
            dx.append(e[-1,2]-e[0,2]); sy=e[:,5]; flip.append(np.sum(np.diff(np.sign(sy))!=0)/2)
    net=np.array(net)
    print(kind,'falls',len(net),'with >=1 full turn %.0f%%'%(100*np.mean(net>=1)),'angle sway std med %.0f deg'%np.median(swing),'side drift med %.0f'%np.median(dx),'depth flips/fall med %.1f'%np.median(flip))
