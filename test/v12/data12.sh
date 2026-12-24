#!/bin/bash
. "$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/../../nj_env.sh"   # NJ_ROOT + NJ_TOOLS, relative defaults
T=$NJ_TOOLS; export JAVA_HOME=$T/jdk-17.0.21+9 PATH=$T/jdk-17.0.21+9/bin:$PATH
N=$NJ_ROOT; J=$N/build/jars; STD=$T/kotlinc/kotlinc/lib/kotlin-stdlib.jar; O=/tmp/d12; mkdir -p $O
$T/kotlinc/kotlinc/bin/kotlinc -jvm-target 17 -nowarn -cp $J/core.jar:$J/places.jar -d $O $N/test/v12/SqlJvm.kt $N/test/v12/Data12Test.kt 2>&1 | grep -E "error" -A2
java -cp $O:$J/core.jar:$J/places.jar:$STD:$T/sqlite-jdbc.jar ir.nojum.calendar.test.v12.Data12Test
