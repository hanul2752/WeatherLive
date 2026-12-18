# env: PT LT WB SLO SSP PB_LO PB_SP LB_LO LB_SP ; out dir $1 ; runs seeds 7 11 23 then prints share>=12 and pcts
O=$1; mkdir -p $O/src; D=$(cd "$(dirname "$0")" && pwd)
sed -e 's/^package kr.weathermood.app;//' -e 's/ParticleMotion\.Sample/Sample/g' -e 's/^final class LeafFlight/public final class LeafFlight/' \
 -e "s/WIND_BASE = [0-9.]*f/WIND_BASE = ${WB:-90}f/" -e "s/TAU0_LEAVES = [0-9.]*f/TAU0_LEAVES = ${LT:-0.18}f/" -e "s/TAU0_PETALS = [0-9.]*f/TAU0_PETALS = ${PT:-0.13}f/" \
 -e "s/(0.4d + 1.2d \*/(${SLO:-0.4}d + ${SSP:-1.2}d */" \
 -e "s/0.6f + 0.6f \* s\[2\]/${PB_LO:-0.6}f + ${PB_SP:-0.6}f * s[2]/" -e "s/0.55f + 0.6f \* s\[2\]/${LB_LO:-0.55}f + ${LB_SP:-0.6}f * s[2]/" \
 $D/../../android/app/src/main/java/kr/weathermood/app/LeafFlight.java > $O/src/LeafFlight.java
cp $D/Sample.java $D/Trace.java $O/src/; javac -d $O/cls $O/src/*.java 2>&1 | grep -v Picked
for sd in 7 11 23; do mkdir -p $O/$sd; for k in leaves petals; do java -Dseed=$sd -cp $O/cls Trace $O/$sd/$k.csv $k 2>/dev/null; done; done
python3 - $O <<'PY'
import numpy as np,sys
O=sys.argv[1]
for kind in ('petals','leaves'):
    v=[]
    for sd in (7,11,23):
        a=np.genfromtxt(f'{O}/{sd}/{kind}.csv',delimiter=',',skip_header=1)
        for i in range(12):
            d=a[a[:,1]==i]; g=d[:,6]
            for gen in np.unique(g)[1:-1]:
                e=d[g==gen]; e=e[(e[:,2]>-20)&(e[:,2]<420)&(e[:,3]>-20)&(e[:,3]<887)]
                if len(e)>=90 and e[-1,3]-e[0,3]>300: v.append(867*(e[-1,0]-e[0,0])/(e[-1,3]-e[0,3]))
    v=np.array(v); print(' ',kind,'p10/50/90/max',np.round(np.percentile(v,[10,50,90,100]),1),'>=10s %.0f%% >=12s %.0f%%'%(100*(v>=10).mean(),100*(v>=12).mean()))
PY
