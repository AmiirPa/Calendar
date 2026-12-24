#!/bin/bash
# v12.0.6 minimal-mode DARK (and astral light/dark) overlap check on the 12.0.6 jars
. "$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/../nj_env.sh"   # NJ_ROOT + NJ_TOOLS, relative defaults
N=$NJ_ROOT; O=$N/v12shots/v1206min; mkdir -p $O; J=${J:-/tmp/gatejars_1206}
T="nav 0;wait 400;shot X_tab0;scroll 700;shot X_tab0b;scroll 700;shot X_tab0c;nav 1;wait 400;shot X_tab1;scroll 700;shot X_tab1b;nav 2;wait 400;shot X_tab2;scroll 700;shot X_tab2b;scroll 700;shot X_tab2c;nav 3;wait 400;shot X_tab3;scroll 700;shot X_tab3b;scroll 700;shot X_tab3c"
NJ_JARS=$J NJ_PREV=/tmp/v9p1206m CHECK=min_dark_360 timeout 1400 $N/test/v9/run.sh $O "w 360;clean;dark;wait 300;${T//X/d}" > /tmp/r1206min_d.log 2>&1 &
NJ_JARS=$J NJ_PREV=/tmp/v9p1206a CHECK=astral_dark_360 timeout 1400 $N/test/v9/run.sh $O "w 360;astral;dark;wait 300;${T//X/ad};nav 0;open notif6;settle;wait 400;shot ad_notif" > /tmp/r1206min_ad.log 2>&1 &
NJ_JARS=$J NJ_PREV=/tmp/v9p1206b CHECK=astral_light_360 timeout 1400 $N/test/v9/run.sh $O "w 360;astral;light;wait 300;${T//X/al};nav 0;open notif6;settle;wait 400;shot al_notif" > /tmp/r1206min_al.log 2>&1 &
wait
for f in $O/check/*.txt; do echo "$(basename $f): $(grep -c '^  ' $f)"; done
