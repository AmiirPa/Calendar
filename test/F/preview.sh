#!/bin/bash
# JVM preview of Module F's pure UI: compiles core + gfx/ui + gfx/data + test/F, renders PNGs to test/F/out
. "$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/../../nj_env.sh"   # NJ_ROOT + NJ_TOOLS, relative defaults
set -e
T=$NJ_TOOLS; export JAVA_HOME=$T/jdk-17.0.21+9 PATH=$T/jdk-17.0.21+9/bin:$PATH
N=$NJ_ROOT; OUT=${OUT:-/tmp/njf_prev}; S=$N/src/main/java/ir/nojum/calendar
if [ -z "$NOCOMPILE" ]; then rm -rf $OUT; mkdir -p $OUT
  $T/kotlinc/kotlinc/bin/kotlinc -jvm-target 17 -nowarn -d $OUT $S/core $S/gfx/ui $S/gfx/data $S/gfx/gl/Shaders.kt $S/gfx/gl/Mat.kt $N/test/F 2>&1 | grep -E "error|exception" -A2 && exit 1 || true; fi
java -Djava.awt.headless=true -cp $OUT:$T/kotlinc/kotlinc/lib/kotlin-stdlib.jar ${MAIN:-ir.nojum.calendar.test.f.Preview} "$@"
