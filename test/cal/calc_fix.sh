#!/bin/bash
# v13.1.2 calc fix-pass gate: compiles cal/ + core/Res.kt + CalcFix.kt (astro/Seasons comparison when NJ_ASTRO_JAR is set). Exit 0 = PASS.
. "$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/../../nj_env.sh"   # NJ_ROOT + NJ_TOOLS, relative defaults
T=$NJ_TOOLS; export JAVA_HOME=$T/jdk-17.0.21+9 PATH=$T/jdk-17.0.21+9/bin:$PATH
R=${NJ_ROOT:-$(cd "$(dirname "$0")/../.." && pwd)}; O=/tmp/nj_calcfix; rm -rf $O; mkdir -p $O
A=${NJ_ASTRO_JAR:-${NJ_BUILD:-$R/build}/jars/astro.jar}; [ -f "$A" ] || A=""
$T/kotlinc/kotlinc/bin/kotlinc -nowarn -jvm-target 17 $R/src/main/java/ir/nojum/calendar/core/Res.kt $R/src/main/java/ir/nojum/calendar/cal/*.kt $R/test/cal/CalcFix.kt -d $O 2>&1 | grep -v "^warning" | grep -B1 -A3 error
cd $R && java -cp $O:$A:$T/kotlinc/kotlinc/lib/kotlin-stdlib.jar CalcFixKt
