#!/bin/bash
# r1204.sh <outdir> : v12.0.4 JVM renders + overlap check (light/dark × 360/412 dp). One JVM per config, 2 at a time (2 CPUs).
. "$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/../nj_env.sh"   # NJ_ROOT + NJ_TOOLS, relative defaults
N=$NJ_ROOT; O=$1; mkdir -p $O/check
rm -f /tmp/v9prev/c/ok; $N/test/v9/run.sh /tmp/warm "w 360;shot w" > /tmp/r1204_warm.log 2>&1   # compile Shots once
run() { W=$1; M=$2; P=${M}_$W
S="w $W;$M;wait 200"
S="$S;open nt-hour;settle;wait 300;shot ${P}_nt_hour1;scroll 700;shot ${P}_nt_hour2;back;wait 300;open nt-qamar;settle;wait 300;shot ${P}_nt_qamar;back;wait 300"
S="$S;open nt-salawat;settle;wait 300;shot ${P}_nt_salawat;back;wait 300;open statusbar;settle;wait 300;shot ${P}_statusbar;back;wait 300"
S="$S;open notifs;settle;wait 300;shot ${P}_notifs;back;wait 300;open datetpl;settle;wait 300;shot ${P}_datetpl1;scroll 700;shot ${P}_datetpl2;back;wait 300;open seconds;settle;wait 300;shot ${P}_seconds;back;wait 300"
S="$S;kv hours.view 0;open hours;settle;wait 500;shot ${P}_hours_dial;back;wait 300;kv hours.view 1;open hours;settle;wait 500;shot ${P}_hours_strip;back;wait 300;kv hours.view 2;open hours;settle;wait 500;shot ${P}_hours_list;back;wait 300"
S="$S;kv prayer.view 0;open prayer;settle;wait 500;shot ${P}_prayer_cards;back;wait 300;kv prayer.view 1;open prayer;settle;wait 500;shot ${P}_prayer_list;back;wait 300"
S="$S;kv sco.view 0;open scorpio;settle;wait 2500;settle;shot ${P}_sco_all;back;wait 300;kv sco.view 1;open scorpio;settle;wait 2500;settle;shot ${P}_sco_list;back;wait 300;kv sco.view 2;open scorpio;settle;wait 2500;settle;shot ${P}_sco_year;back;wait 300"
S="$S;kv ah.view 0;open activity-hours;settle;wait 500;shot ${P}_act_timeline;back;wait 300;kv ah.view 2;open activity-hours;settle;wait 500;shot ${P}_act_table;back;wait 300"
S="$S;home 0 0;wait 400;shot ${P}_grid_shamsi;home 0 1;wait 400;shot ${P}_grid_qamari;home 0 2;wait 400;shot ${P}_grid_miladi;home 2 0;wait 500;shot ${P}_day_cards;kv day.view 1;home 2 0;wait 500;shot ${P}_day_list;scroll 600;shot ${P}_day_list2;kv day.view 0;home 0 0;wait 300"
CHECK=n_$P timeout 1500 $N/test/v9/run.sh $O "$S" > /tmp/r1204_$P.log 2>&1
NOW=1796877000000 CHECK=dec_$P timeout 600 $N/test/v9/run.sh $O "w $W;$M;wait 200;home 0 2;wait 400;shot ${P}_dec_miladi;home 0 0;wait 400;shot ${P}_dec_shamsi" > /tmp/r1204d_$P.log 2>&1
}
run 360 light & run 360 dark & wait
run 412 light & run 412 dark & wait
for f in $O/check/*.txt; do echo "$(basename $f): $(grep -c '^  ' $f)"; done
