#!/bin/bash
# fix-core regressions: compiles core/ + cal/ + FixCore.kt and runs it against the repo's assets.
T=${NJ_TOOLS:-/workspace/work/tools}; export JAVA_HOME=$T/jdk-17.0.21+9 PATH=$T/jdk-17.0.21+9/bin:$PATH
R=${NJ_ROOT:-$(cd "$(dirname "$0")/../.." && pwd)}; O=${OUT:-/tmp/nj_fixcore}; rm -rf $O; mkdir -p $O
$T/kotlinc/kotlinc/bin/kotlinc -nowarn -jvm-target 17 $R/src/main/java/ir/nojum/calendar/core/*.kt $R/src/main/java/ir/nojum/calendar/cal/*.kt $R/test/cal/FixCore.kt -d $O 2>&1 | grep -v "^warning" || true
cd $R && java -Dnj.assets=$R/assets -cp $O:$T/kotlinc/kotlinc/lib/kotlin-stdlib.jar FixCoreKt
