#!/bin/bash
# #103 notification font + digits gate. Usage: test/v12/notif_font_gate.sh [src_root]   (exit 1 on any failure)
. "$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/../../nj_env.sh"   # NJ_ROOT + NJ_TOOLS, relative defaults
T=$NJ_TOOLS; export JAVA_HOME=$T/jdk-17.0.21+9 PATH=$T/jdk-17.0.21+9/bin:$PATH
N=${NJ_ROOT:-$(cd "$(dirname "$0")/../.." && pwd)}; J=${NJ_JARS:-${NJ_BUILD:-$N/build}/jars}; STD=$T/kotlinc/kotlinc/lib/kotlin-stdlib.jar; O=/tmp/nfg; rm -rf $O; mkdir -p $O
SRC=${1:-$N/src/main/java/ir/nojum/calendar}
python3 $N/test/v12/notif_font_static.py $SRC; st=$?
python3 $N/test/v12/notif_icon_static.py $SRC || st=1   # #104 one day-number icon
CP=$J/core.jar:$J/astro.jar:$J/cal.jar:$J/places.jar:$J/ikh.jar:$J/conv.jar:$J/data.jar:$J/gl.jar:$J/ui.jar
$T/kotlinc/kotlinc/bin/kotlinc -jvm-target 17 -nowarn -cp $CP -d $O $N/test/F/AwtG2.kt $N/test/v12/Notif13Test.kt $N/test/v12/NotifFontGate.kt 2>&1 | grep -E "error" -A2 | head -30
java -Djava.awt.headless=true -cp $O:$CP:$STD ir.nojum.calendar.test.v12.NotifFontGate; jt=$?
if [ $st -ne 0 ] || [ $jt -ne 0 ]; then echo "notif_font_gate: FAIL"; exit 1; fi; echo "notif_font_gate: PASS"
