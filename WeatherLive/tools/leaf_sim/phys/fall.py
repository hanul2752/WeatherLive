import numpy as np,sys
S=sys.argv[1]
for kind in ('leaves','petals'):
    a=np.genfromtxt(S+'/'+kind+'.csv',delimiter=',',skip_header=1)
    v=[]
    for i in range(12):
        d=a[a[:,1]==i]; g=d[:,6]
        for gen in np.unique(g)[1:-1]:
            e=d[g==gen]; e=e[(e[:,2]>-20)&(e[:,2]<420)&(e[:,3]>-20)&(e[:,3]<887)]
            if len(e)>30: v.append((e[-1,3]-e[0,3])/(e[-1,0]-e[0,0]))
    v=np.array(v); x,y=a[:,2],a[:,3]
    print(kind,'fall one screen s p10/50/90/max',np.round(np.percentile(867/np.maximum(v,1),[10,50,90,100]),1),' off above %.0f%% below %.0f%% left %.0f%% right %.0f%%'%(100*np.mean(y<-20),100*np.mean(y>887),100*np.mean(x<-20),100*np.mean(x>420)))
