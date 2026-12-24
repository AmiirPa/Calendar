#!/bin/bash
# v12.0.7 renders: new REQUESTS pages (sun/moon charts, telescope, planet compare) light+dark 360 with the overlap checker
. "$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/../nj_env.sh"   # NJ_ROOT + NJ_TOOLS, relative defaults
N=$NJ_ROOT; O=$N/v12shots/v1207; mkdir -p $O; J=${J:-/tmp/j1207}
run() { M=$1; P=${M}_360
S="w 360;clean;$M;wait 300;open sunmoon-charts;settle;wait 2500;settle;shot ${P}_smc1;scroll 700;shot ${P}_smc2;scroll 700;shot ${P}_smc3;scroll 700;shot ${P}_smc4;scroll 700;shot ${P}_smc5;back;wait 400"
S="$S;open telescope-calc;settle;wait 600;shot ${P}_tel1;scroll 700;shot ${P}_tel2;scroll 700;shot ${P}_tel3;back;wait 400"
S="$S;open planet-compare;settle;wait 4000;settle;shot ${P}_pc1;scroll 700;shot ${P}_pc2;scroll 700;shot ${P}_pc3;back;wait 300"
NJ_JARS=$J NJ_PREV=/tmp/v9p1207$M CHECK=p_$P timeout 1700 $N/test/v9/run.sh $O "$S" > /tmp/r1207_$P.log 2>&1
}
run light & run dark & wait
for f in $O/check/*.txt; do echo "$(basename $f): $(grep -c '^  ' $f)"; done
