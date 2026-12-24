#!/bin/bash
# v13.1: JVM test — nearest place for the default Tehran coordinates is «تهران».
. "$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/../../nj_env.sh"   # NJ_ROOT + NJ_TOOLS, relative defaults
N=${NJ_ROOT:-$(cd "$(dirname "$0")/../.." && pwd)}; T=$NJ_TOOLS; export JAVA_HOME=$T/jdk-17.0.21+9 PATH=$T/jdk-17.0.21+9/bin:$PATH
J=${NJ_BUILD:-$N/build}/jars; STD=$T/kotlinc/kotlinc/lib/kotlin-stdlib.jar; O=/tmp/nj_tehran; rm -rf $O; mkdir -p $O
CP=$J/core.jar:$J/astro.jar:$J/cal.jar:$J/places.jar
$T/kotlinc/kotlinc/bin/kotlinc -jvm-target 17 -nowarn -cp $CP -d $O $N/test/places/TehranNearestTest.kt 2>&1 | grep -E "error" -A2
cd $N && java -DNJ_ROOT=$N -cp $O:$CP:$STD placestest.tehran.TehranNearestTestKt
