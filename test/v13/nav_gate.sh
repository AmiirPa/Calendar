#!/bin/bash
# «سبک منوی پایین»: NavStyleTest (eight real looks, RTL slot order, ≥ 48 × 48 dp slots; compact + responsive bars at 320, 360, 412,
# 600, 840 dp and landscape 892 dp × font 1.0 / 1.3, 5 and 3 tabs, light/dark: bar heights, icon / label sizes, width class, centred
# ≤ 480 dp, smooth with the width; glass looks 4–7: slide ≤ 250 ms / instant with motion off, touches outside the bar reach the page,
# hump / circle centred, compact circle halo, frosted notch gap, labels never cut). The widths run as parallel JVMs.
. "$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/../../nj_env.sh"   # NJ_ROOT + NJ_TOOLS, relative defaults
T=$NJ_TOOLS; export JAVA_HOME=$T/jdk-17.0.21+9 PATH=$T/jdk-17.0.21+9/bin:$PATH
N=${NJ_ROOT:-$(cd "$(dirname "$0")/../.." && pwd)}; J=${NJ_BUILD:-$N/build}/jars; STD=$T/kotlinc/kotlinc/lib/kotlin-stdlib.jar; O=/tmp/navgate; rm -rf $O; mkdir -p $O
CP=$J/core.jar:$J/astro.jar:$J/cal.jar:$J/places.jar:$J/ikh.jar:$J/conv.jar:$J/data.jar:$J/gl.jar:$J/ui.jar
$T/kotlinc/kotlinc/bin/kotlinc -jvm-target 17 -nowarn -cp $CP -d $O $N/test/F/AwtG2.kt $N/test/v13/NavStyleTest.kt 2>&1 | grep -E "error" -A2
WIDTHS=${NAV_WIDTHS:-320 360 412 600 840 892}; rc=0; pids=()
for w in $WIDTHS; do NJ_ROOT=$N java -Djava.awt.headless=true -cp $O:$CP:$STD ir.nojum.calendar.test.v13.NavStyleTest $w > $O/w$w.txt 2>&1 & pids+=($!); done
for p in "${pids[@]}"; do wait $p || rc=1; done
for w in $WIDTHS; do echo "== ${w} dp"; grep -v "^$" $O/w$w.txt | tail -40; done
[ $rc -eq 0 ] && echo "nav_gate: PASS (widths $WIDTHS)" || echo "nav_gate: FAIL"
exit $rc
