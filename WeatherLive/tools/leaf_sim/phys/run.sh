# Usage: run.sh <out dir>  — traces leaves/petals through the app's own code (LeafFlightTraceTest) and prints flight stats.
H=$(cd "$(dirname "$0")" && pwd); S=$1; mkdir -p $S; cd "$H/../../../android"
for k in leaves petals; do FLIGHT_CSV=$S/$k.csv FLIGHT_KIND=$k timeout 900 ./gradlew -q cleanTestDirectReleaseUnitTest testDirectReleaseUnitTest --tests '*LeafFlightTraceTest*' 2>&1 | grep -i error | head; done
python3 "$H/meas.py" $S
