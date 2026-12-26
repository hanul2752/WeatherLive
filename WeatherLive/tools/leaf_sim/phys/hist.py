import numpy as np,sys
for S in sys.argv[1:]:
  for kind in ('leaves','petals'):
    a=np.genfromtxt(S+'/'+kind+'.csv',delimiter=',',skip_header=1)
    a=a[a[:,0]>10]; x,y=a[:,2],a[:,3]; m=(x>0)&(x<400)&(y>0)&(y<867); nf=len(np.unique(a[:,0]))
    h,_,_=np.histogram2d(y[m],x[m],bins=(4,2),range=((0,867),(0,400)))
    print(S.split('/')[-1],kind,'in view %.1f'%(m.sum()/nf),'grid 4x2 (rows top->bottom, left|right):',' '.join('%.1f|%.1f'%tuple(r) for r in h/nf))
