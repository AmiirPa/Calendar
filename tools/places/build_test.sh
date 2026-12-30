#!/bin/bash
# compile module C (pure Kotlin) + test main on the JVM and run it
set -e
NJ_ROOT=${NJ_ROOT:-$(cd "$(dirname "$0")/../.." && pwd)}; export NJ_ROOT   # repo root
export JAVA_HOME=${NJ_TOOLS:-/workspace/work/tools}/jdk-17.0.21+9; export PATH=$JAVA_HOME/bin:$PATH
NJ=$NJ_ROOT; OUT=$NJ/tools/places/build
mkdir -p $OUT
${NJ_TOOLS:-/workspace/work/tools}/kotlinc/kotlinc/bin/kotlinc -nowarn -d $OUT \
  $NJ/src/main/java/ir/nojum/calendar/core/Res.kt $NJ/src/main/java/ir/nojum/calendar/core/Lzma.kt $NJ/src/main/java/ir/nojum/calendar/places/*.kt $NJ/test/places/PlacesTest.kt 2>&1 | grep -v '^warning' || true
java -Xmx512m -cp $OUT:${NJ_TOOLS:-/workspace/work/tools}/kotlinc/kotlinc/lib/kotlin-stdlib.jar placestest.PlacesTestKt
