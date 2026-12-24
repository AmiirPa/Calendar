#!/bin/bash
# r1203c.sh <outdir> : month grids (شمسی/قمری/میلادی) light+dark 360 & 412 dp, plus a DECEMBER Gregorian grid (NOW=2026-12-10)
. "$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/../nj_env.sh"   # NJ_ROOT + NJ_TOOLS, relative defaults
N=$NJ_ROOT; O=$1; mkdir -p $O/check
for W in 360 412; do for M in light dark; do P=${M}_$W
S="w $W;$M;wait 200;home 0 0;wait 400;shot ${P}_grid_shamsi;home 0 1;wait 400;shot ${P}_grid_qamari;home 0 2;wait 400;shot ${P}_grid_miladi;home 0 0;wait 300;scroll 500;shot ${P}_scrolled_title"
( CHECK=c_$P NJ_PREV=/tmp/v9prev_$P timeout 1000 $N/test/v9/run.sh $O "$S" > /tmp/r1203c_$P.log 2>&1 ) &
( NOW=1796877000000 CHECK=dec_$P NJ_PREV=/tmp/v9prev_d$P timeout 1000 $N/test/v9/run.sh $O "w $W;$M;wait 200;home 0 2;wait 400;shot ${P}_dec_miladi;home 0 0;wait 400;shot ${P}_dec_shamsi" > /tmp/r1203d_$P.log 2>&1 ) &
done; done; wait
for f in $O/check/c_*.txt $O/check/dec_*.txt; do echo "$(basename $f): $(grep -c '^  ' $f)"; done
