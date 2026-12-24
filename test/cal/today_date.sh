#!/bin/bash
# wrong-date regression test (v13.1.1): compiles cal/ + TodayDate.kt and checks 2026-12-21 = 1405/09/30.
. "$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/../../nj_env.sh"   # NJ_ROOT + NJ_TOOLS, relative defaults
T=$NJ_TOOLS; export JAVA_HOME=$T/jdk-17.0.21+9 PATH=$T/jdk-17.0.21+9/bin:$PATH
R=${NJ_ROOT:-$(cd "$(dirname "$0")/../.." && pwd)}; O=/tmp/nj_today; rm -rf $O; mkdir -p $O
$T/kotlinc/kotlinc/bin/kotlinc -nowarn -jvm-target 17 $R/src/main/java/ir/nojum/calendar/core/Res.kt $R/src/main/java/ir/nojum/calendar/cal/*.kt $R/test/cal/TodayDate.kt -d $O 2>&1 | grep -v "^warning" || true
java -cp $O:$T/kotlinc/kotlinc/lib/kotlin-stdlib.jar TodayDateKt
