#!/bin/bash
# 13.2.1: JVM tests for the سعد/نحس rules, day boundary and Scorpio table. Needs core/astro/cal jars (compile_check or build.sh).
T=${NJ_TOOLS:-/workspace/work/tools}; export JAVA_HOME=$T/jdk-17.0.21+9 PATH=$T/jdk-17.0.21+9/bin:$PATH
N=${NJ_ROOT:-$(cd "$(dirname "$0")/../.." && pwd)}; J=${NJ_BUILD:-$N/build}/jars; STD=$T/kotlinc/kotlinc/lib/kotlin-stdlib.jar; O=${TMPDIR:-/tmp}/saadrules; rm -rf $O; mkdir -p $O
CP=$J/core.jar:$J/astro.jar:$J/cal.jar
$T/kotlinc/kotlinc/bin/kotlinc -jvm-target 17 -nowarn -cp $CP -d $O $N/test/saad/SaadRulesTest.kt 2>&1 | grep -E "error" -A2
java -Dnj.assets=$N/assets -cp $O:$CP:$STD ir.nojum.calendar.test.saad.SaadRulesTest
