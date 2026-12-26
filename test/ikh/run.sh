#!/bin/bash
# Compile & run module D JVM tests
set -e
T=/workspace/work/tools; export JAVA_HOME=$T/jdk-17.0.21+9 PATH=$T/jdk-17.0.21+9/bin:$PATH
R=/workspace/work/nj; O=/tmp/ikh_build; rm -rf $O; mkdir -p $O
$T/kotlinc/kotlinc/bin/kotlinc -jvm-target 17 -nowarn -d $O $R/src/main/java/ir/nojum/calendar/core/Res.kt $R/src/main/java/ir/nojum/calendar/core/Lzma.kt $R/src/main/java/ir/nojum/calendar/ikh/*.kt $R/test/ikh/IkhTest.kt 2>&1 | grep -v "^warning" || true
java -cp $O:$T/kotlinc/kotlinc/lib/kotlin-stdlib.jar IkhTestKt
