#!/bin/bash
# v12.0.12 renders: home/tools/reminders/settings/weather in clean+astral × light/dark, + Material You (sample palette) — overlap checker on.
. "$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/../nj_env.sh"   # NJ_ROOT + NJ_TOOLS, relative defaults
N=$NJ_ROOT; O=$N/v12shots/v1212; mkdir -p $O; J=${J:-$N/build/jars}; W=${1:-360}
run() { ST=$1; M=$2; X=$3; P=${ST}${X}_${M}_${W}
S="w $W;$ST;$M;$X;wait 400;nav 0;settle;wait 3000;shot ${P}_home_1;scroll 700;shot ${P}_home_2;scroll 700;shot ${P}_home_3"
S="$S;nav 3;settle;shot ${P}_set_1;scroll 700;shot ${P}_set_2;scroll 700;shot ${P}_set_3;scroll 700;shot ${P}_set_4;scroll 700;shot ${P}_set_5"
S="$S;nav 1;settle;shot ${P}_tools_1;nav 2;settle;shot ${P}_rem_1;open weather;settle;wait 20000;settle;shot ${P}_wx_1;scroll 700;shot ${P}_wx_2;back"
NJ_JARS=$J NJ_PREV=/tmp/v9p1212$P CHECK=q_$P timeout 2400 $N/test/v9/run.sh $O "$S" > /tmp/r1212_$P.log 2>&1
}
run clean light "" & run clean dark "" & run astral light "" & run astral dark "" & run clean light dyn & run clean dark dyn & wait
for f in $O/check/q_*.txt; do echo "$(basename $f): $(grep -c '^  ' $f)"; done
