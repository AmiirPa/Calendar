#!/bin/bash
# Compile Module A (astro) + core/Res + test mains on the JVM and run a test main.
. "$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/../../nj_env.sh"   # NJ_ROOT + NJ_TOOLS, relative defaults
T=$NJ_TOOLS; export JAVA_HOME=$T/jdk-17.0.21+9 PATH=$T/jdk-17.0.21+9/bin:$PATH
N=$NJ_ROOT; OUT=$N/tools/astro/build; mkdir -p $OUT
STD=$T/kotlinc/kotlinc/lib/kotlin-stdlib.jar
if [ "$1" != "run" ]; then
rm -rf $OUT/classes; mkdir -p $OUT/classes
$T/kotlinc/kotlinc/bin/kotlinc -jvm-target 17 -nowarn -d $OUT/classes \
  $N/src/main/java/ir/nojum/calendar/core/Res.kt $(find $N/src/main/java/ir/nojum/calendar/astro -name "*.kt") $(find $N/test/astro -name "*.kt") 2>&1 | grep -v "^warning" 
shift
else shift; fi
for m in "$@"; do java -cp $OUT/classes:$STD $m; done
