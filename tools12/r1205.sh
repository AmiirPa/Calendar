#!/bin/bash
. "$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/../nj_env.sh"   # NJ_ROOT + NJ_TOOLS, relative defaults
N=$NJ_ROOT; O=$N/v12shots/v1205; mkdir -p $O
export NJ_JARS=/tmp/j1205 NJ_PREV=/tmp/v9p1205
run() { W=$1; M=$2; P=${M}_$W
S="w $W;$M;wait 200;open sunscene;settle;wait 600;shot ${P}_sun;scroll 600;shot ${P}_sun2;back;wait 300"
S="$S;open shari-exact;settle;wait 3000;settle;shot ${P}_shari1;scroll 700;shot ${P}_shari2;scroll 700;shot ${P}_shari3;back;wait 300"
S="$S;open todo;settle;wait 300;shot ${P}_todo;back;wait 300;open shia;settle;wait 300;shot ${P}_shia1;scroll 700;shot ${P}_shia2;back;wait 300"
S="$S;open statusbar;settle;wait 300;shot ${P}_statusbar;back;wait 300;home 0 1;wait 400;shot ${P}_grid_qamari;home 0 2;wait 400;shot ${P}_grid_miladi;home 0 0;wait 300"
CHECK=n_$P timeout 1500 $N/test/v9/run.sh $O "$S" > /tmp/r1205_$P.log 2>&1
NOW=1796877000000 CHECK=dec_$P timeout 600 $N/test/v9/run.sh $O "w $W;$M;wait 200;home 0 2;wait 400;shot ${P}_dec_miladi;home 0 1;wait 400;shot ${P}_dec_qamari" > /tmp/r1205d_$P.log 2>&1
}
run 360 light & run 360 dark & wait
for f in $O/check/*.txt; do echo "$(basename $f): $(grep -c '^  ' $f)"; done
