#!/bin/bash
# Module B (cal) JVM tests: compile cal/ + core/Res.kt + test main, run.
. "$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/../../nj_env.sh"   # NJ_ROOT + NJ_TOOLS, relative defaults
set -e
T=$NJ_TOOLS; export JAVA_HOME=$T/jdk-17.0.21+9 PATH=$T/jdk-17.0.21+9/bin:$PATH
R=${NJ_ROOT:-$(cd "$(dirname "$0")/../.." && pwd)}; export NJ_ROOT=$R; O=/tmp/nj_cal_test; rm -rf $O; mkdir -p $O
$T/kotlinc/kotlinc/bin/kotlinc -nowarn -jvm-target 17 $R/src/main/java/ir/nojum/calendar/core/Res.kt $R/src/main/java/ir/nojum/calendar/cal/*.kt $R/test/cal/CalTest.kt -d $O 2>&1 | grep -v "^warning" || true
cd $R && java -cp $O:$T/kotlinc/kotlinc/lib/kotlin-stdlib.jar CalTestKt
