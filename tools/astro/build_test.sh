#!/bin/bash
# Compile Module A (astro) + core/Res + test mains on the JVM and run a test main.
NJ_ROOT=${NJ_ROOT:-$(cd "$(dirname "$0")/../.." && pwd)}; export NJ_ROOT   # repo root
T=${NJ_TOOLS:-/workspace/work/tools}; export JAVA_HOME=$T/jdk-17.0.21+9 PATH=$T/jdk-17.0.21+9/bin:$PATH
N=$NJ_ROOT; OUT=$N/tools/astro/build; mkdir -p $OUT
STD=$T/kotlinc/kotlinc/lib/kotlin-stdlib.jar
if [ "$1" != "run" ]; then
rm -rf $OUT/classes; mkdir -p $OUT/classes
$T/kotlinc/kotlinc/bin/kotlinc -jvm-target 17 -nowarn -d $OUT/classes \
  $N/src/main/java/ir/nojum/calendar/core/Res.kt $N/src/main/java/ir/nojum/calendar/core/Lzma.kt $(find $N/src/main/java/ir/nojum/calendar/astro -name "*.kt") $(find $N/test/astro -name "*.kt") 2>&1 | grep -v "^warning" 
shift
else shift; fi
for m in "$@"; do java -cp $OUT/classes:$STD $m; done
