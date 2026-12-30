#!/bin/bash
# 12.0.11: deflated-asset first-run proof on a built APK. Usage: test/v12/firstrun.sh <apk>
NJ_ROOT=${NJ_ROOT:-$(cd "$(dirname "$0")/../.." && pwd)}; export NJ_ROOT   # repo root
T=${NJ_TOOLS:-/workspace/work/tools}; export JAVA_HOME=$T/jdk-17.0.21+9 PATH=$T/jdk-17.0.21+9/bin:$PATH
N=$NJ_ROOT; J=${NJ_BUILD:-$N/build}/jars; STD=$T/kotlinc/kotlinc/lib/kotlin-stdlib.jar; O=/tmp/frc; rm -rf $O; mkdir -p $O
CP=$J/core.jar:$J/astro.jar:$J/places.jar
JAVA_OPTS=-Xmx2g $T/kotlinc/kotlinc/bin/kotlinc -jvm-target 17 -nowarn -cp $CP -d $O $N/test/v12/SqlJvm.kt $N/test/v12/Data12Test.kt $N/test/v12/FirstRun.kt 2>&1 | grep -E "error" -A2
java -Xmx2g -Dnj.assets=/nonexistent -cp $O:$CP:$STD:$T/sqlite-jdbc.jar ir.nojum.calendar.test.v12.FirstRun ${1:-$N/build/base.apk} /tmp/fr_db12
