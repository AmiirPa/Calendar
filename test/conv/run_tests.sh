#!/bin/bash
# Compile Module E and run offline + live tests on the JVM.
. "$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/../../nj_env.sh"   # NJ_ROOT + NJ_TOOLS, relative defaults
set -e
export JAVA_HOME=$NJ_TOOLS/jdk-17.0.21+9; export PATH=$JAVA_HOME/bin:$PATH
K=$NJ_TOOLS/kotlinc/kotlinc; NJ=$NJ_ROOT; OUT=${OUT:-/tmp/convbuild}
rm -rf $OUT; mkdir -p $OUT
$K/bin/kotlinc $NJ/src/main/java/ir/nojum/calendar/core/Res.kt $NJ/src/main/java/ir/nojum/calendar/conv/*.kt -d $OUT/classes 2>&1 | grep -v '^warning' || true
$K/bin/kotlinc $NJ/test/conv/ConvTest.kt $NJ/test/conv/LiveTest.kt -cp $OUT/classes -d $OUT/test 2>&1 | grep -v '^warning' || true
CP=$OUT/classes:$OUT/test:$K/lib/kotlin-stdlib.jar
java -cp $CP ir.nojum.calendar.conv.test.ConvTestKt
[ "$1" == "--live" ] && java -cp $CP ir.nojum.calendar.conv.test.LiveTestKt
exit 0
