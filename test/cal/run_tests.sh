#!/bin/bash
# Module B (cal) JVM tests: compile cal/ + core/*.kt + test main, run.
set -e
NJ_ROOT=${NJ_ROOT:-$(cd "$(dirname "$0")/../.." && pwd)}; export NJ_ROOT   # repo root
T=${NJ_TOOLS:-/workspace/work/tools}; export JAVA_HOME=$T/jdk-17.0.21+9 PATH=$T/jdk-17.0.21+9/bin:$PATH
R=$NJ_ROOT; O=/tmp/nj_cal_test; rm -rf $O; mkdir -p $O
$T/kotlinc/kotlinc/bin/kotlinc -nowarn -jvm-target 17 $R/src/main/java/ir/nojum/calendar/core/*.kt $R/src/main/java/ir/nojum/calendar/cal/*.kt $R/test/cal/CalTest.kt -d $O 2>&1 | grep -v "^warning" || true
cd $R && java -cp $O:$T/kotlinc/kotlinc/lib/kotlin-stdlib.jar CalTestKt
