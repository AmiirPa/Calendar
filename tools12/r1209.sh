#!/bin/bash
# v12.0.9 renders: Pages1209 (5 pages) at W dp, font F, light/dark, with the overlap checker. Usage: r1209.sh W F
. "$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/../nj_env.sh"   # NJ_ROOT + NJ_TOOLS, relative defaults
N=$NJ_ROOT; O=$N/v12shots/v1209; mkdir -p $O; J=${J:-/tmp/j1209}; W=${1:-360}; F=${2:-1.0}
run() { M=$1; P=${M}_${W}_${F/./}
S="w $W;kv font.scale $F;clean;$M;wait 300"
for pg in ${PAGES:-moon-occult transits-mv planet-motion night-altaz year-compare share-studio}; do
  S="$S;open $pg;settle;wait 20000;settle;shot ${P}_${pg}_1;scroll 700;shot ${P}_${pg}_2;scroll 700;shot ${P}_${pg}_3;scroll 700;shot ${P}_${pg}_4;scroll 700;shot ${P}_${pg}_5;scroll 700;shot ${P}_${pg}_6;back;wait 400"
done
NJ_JARS=$J NJ_PREV=/tmp/v9p1209$M$W CHECK=p${TAG}_$P timeout 2400 $N/test/v9/run.sh $O "$S" > /tmp/r1209_$P.log 2>&1
}
run light & run dark & wait
for f in $O/check/p${TAG}_*${W}_${F/./}*.txt; do echo "$(basename $f): $(grep -c '^  ' $f)"; done
