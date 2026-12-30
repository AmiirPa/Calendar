#!/bin/bash
# v10/v12 overlap / clip / ellipsis / fit gate. Renders the P0 screens at widths 320/360/412 dp × font scale 1.0/1.3 (fa UI; the app has
# no English UI yet) in light and dark and FAILS (exit 1) on any issue. Usage: test/v10/gate.sh [run|collect]
N=${NJ_ROOT:-$(cd "$(dirname "$0")/../.." && pwd)}; O=$N/v10shots/gate; mkdir -p $O/check
PAGES="home 0 0;wait 300;shot home1;scroll 700;shot home2;scroll 700;shot home3;home 1 1;wait 200;scroll 900;shot homew;home 0 0;nav 4;wait 400;shot set1;scroll 700;shot set2;nav 0;open notif6;settle;wait 600;shot notif1;scroll 700;shot notif2;back;wait 400;open diagnostics;settle;wait 400;shot diag1;back;wait 400;open glossary;settle;wait 400;shot gloss1;back;wait 400;open saadnahs;settle;wait 900;shot saad1;scroll 700;shot saad2;scroll 700;shot saad3;back;wait 600;open hours;settle;wait 900;shot hours1;back;wait 600;open scorpio;settle;wait 900;shot sco1;scroll 700;shot sco2;back;wait 600;open iran-history;settle;wait 900;call IranHistoryPage setTab 1;wait 300;shot hist1;scroll 700;shot hist2;back;wait 400;open prayer;settle;wait 600;shot prayer1;scroll 700;shot prayer2;back;wait 400;open saad122;settle;wait 600;shot saad122;back;wait 400;nav 2;wait 800;shot sky1;scroll 700;shot sky2;nav 3;wait 500;shot tools1;scroll 700;shot tools2;nav 4;wait 400;sgroup look;settle;wait 500;shot look1;back;wait 300;nav 0"   # v13.1.7: + prayer page, سعد و نحس, sky and tools tabs, appearance settings
if [ "$1" != "collect" ]; then
  NJ_COMPILE_ONLY=1 $N/test/v9/run.sh $O   # compile the harness ONCE (parallel runs used to race on rm -rf + kotlinc of the same dir)
  for W in ${WIDTHS:-320 360 412}; do for F in ${SCALES:-1.0 1.3}; do for M in light dark; do
    rm -f $O/check/g_${W}_${F}_$M.txt   # v11: a crashed run must not leave a stale passing result behind
    ( CHECK=g_${W}_${F}_$M timeout 1500 $N/test/v9/run.sh $O "w $W;kv font.scale $F;$M;wait 300;$PAGES" > $O/log_${W}_${F}_$M.txt 2>&1 ) &
  done; done; wait; done
fi
fail=0; tot=0
for f in $O/check/g_*.txt; do n=$(grep -c "^  " $f); tot=$((tot+n)); [ $n -gt 0 ] && { fail=1; echo "FAIL $(basename $f .txt): $n"; grep "^  " $f | sort | uniq -c | sort -rn | head -8; }; done
c=$(ls $O/check/g_*.txt 2>/dev/null | wc -l)
echo "gate: $c configurations, $tot issue(s)"
# stamp = the md5 of the exact ui/feat/feat9 jars that passed; build.sh pkg compares content, not mtimes (a stale feat.jar cannot ship)
J=${NJ_JARS:-${NJ_BUILD:-$N/build}/jars}
[ $c -eq 12 ] && [ $fail -eq 0 ] && { { date; for m in ui feat feat9; do echo "$m $(md5sum < $J/$m.jar | cut -d' ' -f1)"; done; } > $N/test/v10/gate.ok; echo GATE PASS; exit 0; }
rm -f $N/test/v10/gate.ok; echo GATE FAIL; exit 1
