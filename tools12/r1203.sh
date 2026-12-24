#!/bin/bash
# r1203.sh <outdir> : notif-type pages, status bar, salawat, notifs hub, activity hours (3 views) at 360/412 dp, light+dark, with overlap check
. "$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/../nj_env.sh"   # NJ_ROOT + NJ_TOOLS, relative defaults
N=$NJ_ROOT; O=$1; mkdir -p $O/check
for W in 360 412; do for M in light dark; do P=${M}_$W
S="w $W;$M;wait 200;open nt-hour;settle;wait 300;shot ${P}_nt_hour1;scroll 700;shot ${P}_nt_hour2;back;wait 300;open nt-qamar;settle;wait 300;shot ${P}_nt_qamar;back;wait 300;open nt-salawat;settle;wait 300;shot ${P}_nt_salawat;back;wait 300;open statusbar;settle;wait 300;shot ${P}_statusbar;back;wait 300;open salawat;settle;wait 300;shot ${P}_salawat1;scroll 700;shot ${P}_salawat2;back;wait 300;open notifs;settle;wait 300;shot ${P}_notifs;back;wait 300;kv ah.view 0;open activity-hours;settle;wait 600;shot ${P}_act_timeline;back;wait 300;kv ah.view 1;open activity-hours;settle;wait 600;shot ${P}_act_list;back;wait 300;kv ah.view 2;open activity-hours;settle;wait 600;shot ${P}_act_table;back"
( CHECK=n_$P NJ_PREV=/tmp/v9prev_$P timeout 1000 $N/test/v9/run.sh $O "$S" > /tmp/r1203_$P.log 2>&1 ) &
done; done; wait
for f in $O/check/n_*.txt; do echo "$(basename $f): $(grep -c '^  ' $f)"; done
