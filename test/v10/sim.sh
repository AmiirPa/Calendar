#!/bin/bash
NJ_ROOT=${NJ_ROOT:-$(cd "$(dirname "$0")/../.." && pwd)}; export NJ_ROOT   # repo root
T=${NJ_TOOLS:-/workspace/work/tools}; export JAVA_HOME=$T/jdk-17.0.21+9 PATH=$T/jdk-17.0.21+9/bin:$PATH
N=$NJ_ROOT; J=${NJ_BUILD:-$N/build}/jars; B=/tmp/v10sim; mkdir -p $B; STD=$T/kotlinc/kotlinc/lib/kotlin-stdlib.jar
CP=$J/core.jar:$J/astro.jar:$J/cal.jar:$J/ui.jar:/tmp/v9prev/c
$T/kotlinc/kotlinc/bin/kotlinc -jvm-target 17 -nowarn -cp $CP -d $B $N/test/v10/ParticleSim.kt 2>&1 | grep -A2 error
java -Djava.awt.headless=true -cp $B:$CP:$STD ir.nojum.calendar.test.v10.ParticleSim
