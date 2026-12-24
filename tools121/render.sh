#!/bin/bash
# v12.1 renders of the new pages: tools121/render.sh <tag> <pages...> ; light+dark at W dp (default 360), overlap checker on.
. "$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/../nj_env.sh"   # NJ_ROOT + NJ_TOOLS, relative defaults
N=$NJ_ROOT; O=$N/v12_1shots; mkdir -p $O; W=${W:-360}; F=${F:-1.0}; TAG=$1; shift
run() { M=$1; shift; P=${M}_${W}_${F/./}
S="w $W;kv font.scale $F;clean;$M;wait 300"
for pg in "$@"; do
  S="$S;open $pg;settle;wait 1500;settle;wait 500;shot ${P}_${pg}_1"
  for k in 2 3 4 5 6 7 8; do S="$S;scroll 640;wait 250;shot ${P}_${pg}_$k"; done
  S="$S;back;wait 300"
done
NJ_PREV=/tmp/v121p$M$W CHECK=r121${TAG}_$P timeout 3000 $N/test/v9/run.sh $O "$S" > /tmp/r121_${TAG}_$P.log 2>&1
}
run light "$@" & run dark "$@" & wait
ls $O/check/r121${TAG}_* 2>/dev/null | while read f; do echo "$(basename $f): $(grep -c '^  ' $f)"; done
