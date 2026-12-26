#!/bin/bash
# compile module C (pure Kotlin) + test main on the JVM and run it
set -e
export JAVA_HOME=/workspace/work/tools/jdk-17.0.21+9; export PATH=$JAVA_HOME/bin:$PATH
NJ=/workspace/work/nj; OUT=$NJ/tools/places/build
mkdir -p $OUT
/workspace/work/tools/kotlinc/kotlinc/bin/kotlinc -nowarn -d $OUT \
  $NJ/src/main/java/ir/nojum/calendar/core/Res.kt $NJ/src/main/java/ir/nojum/calendar/core/Lzma.kt $NJ/src/main/java/ir/nojum/calendar/places/*.kt $NJ/test/places/PlacesTest.kt 2>&1 | grep -v '^warning' || true
java -Xmx512m -cp $OUT:/workspace/work/tools/kotlinc/kotlinc/lib/kotlin-stdlib.jar placestest.PlacesTestKt
