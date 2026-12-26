import numpy as np,sys
S=sys.argv[1]
for kind in ('leaves','petals'):
    a=np.genfromtxt(S+'/'+kind+'.csv',delimiter=',',skip_header=1)
    secs=[];up=[];hov=[];spin=[]
    for i in range(12):
        d=a[a[:,1]==i]; g=d[:,6]; t=d[:,0]; y=d[:,3]; ang=d[:,4]
        for gen in np.unique(g)[1:-1]:
            m=g==gen; tt=t[m]; yy=y[m]; inside=tt[(yy>=0)&(yy<=867)]
            if len(inside)>5: secs.append(inside[-1]-inside[0])
        Y=y[::30];G=g[::30];A=ang[::30];ok=np.diff(G)==0;dy=np.diff(Y)[ok]
        up+=list(dy<0);hov+=list(np.abs(dy)<8);spin+=list(np.abs(np.diff(A)[ok])>150)
    s=np.array(secs)
    print(kind,'cross p10/50/90/max',np.round(np.percentile(s,[10,50,90,100]),1),'rising %.0f%% still %.0f%% fast-turn %.0f%%'%(100*np.mean(up),100*np.mean(hov),100*np.mean(spin)))
