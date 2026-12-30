#!/bin/bash
NJ_ROOT=${NJ_ROOT:-$(cd "$(dirname "$0")/../.." && pwd)}; export NJ_ROOT   # repo root
T=${NJ_TOOLS:-/workspace/work/tools}; export JAVA_HOME=$T/jdk-17.0.21+9 PATH=$T/jdk-17.0.21+9/bin:$PATH
N=$NJ_ROOT; J=${NJ_BUILD:-$N/build}/jars; STD=$T/kotlinc/kotlinc/lib/kotlin-stdlib.jar; O=/tmp/d12; mkdir -p $O
$T/kotlinc/kotlinc/bin/kotlinc -jvm-target 17 -nowarn -cp $J/core.jar:$J/places.jar -d $O $N/test/v12/SqlJvm.kt $N/test/v12/Data12Test.kt 2>&1 | grep -E "error" -A2
java -cp $O:$J/core.jar:$J/places.jar:$STD:$T/sqlite-jdbc.jar ir.nojum.calendar.test.v12.Data12Test
