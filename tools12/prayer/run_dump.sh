#!/bin/bash
# compile engine (src cal/*.kt) + Dump.kt and dump exact minutes. Does NOT touch build/ or out/.
. "$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/../../nj_env.sh"   # NJ_ROOT + NJ_TOOLS, relative defaults
set -e
T=$NJ_TOOLS; export JAVA_HOME=$T/jdk-17.0.21+9 PATH=$T/jdk-17.0.21+9/bin:$PATH
R=$NJ_ROOT; H=$R/tools12/prayer; O=/tmp/nj_prayer_dump; rm -rf $O; mkdir -p $O
SRC=${SRC:-$R/src/main/java/ir/nojum/calendar/cal}
$T/kotlinc/kotlinc/bin/kotlinc -nowarn -jvm-target 17 $R/src/main/java/ir/nojum/calendar/core/Res.kt $SRC/*.kt $H/kt/Dump.kt -d $O 2>&1 | grep -v "^warning" || true
java -cp $O:$T/kotlinc/kotlinc/lib/kotlin-stdlib.jar DumpKt $H/official_ut_1404_1405.tsv ${1:-$H/engine_exact.tsv}
