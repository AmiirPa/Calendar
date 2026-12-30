#!/bin/bash
# 13.2.1: scroll / settings flicker gate (JVM, headless) — see ScrollFlicker.kt. Needs the ui/feat/feat9 jars (compile_check or build.sh).
T=${NJ_TOOLS:-/workspace/work/tools}; export JAVA_HOME=$T/jdk-17.0.21+9 PATH=$T/jdk-17.0.21+9/bin:$PATH
N=${NJ_ROOT:-$(cd "$(dirname "$0")/../.." && pwd)}; J=${NJ_BUILD:-$N/build}/jars; STD=$T/kotlinc/kotlinc/lib/kotlin-stdlib.jar; O=${TMPDIR:-/tmp}/flickergate; rm -rf $O; mkdir -p $O
CP=$(for k in core astro cal places ikh conv data gl ui feat feat9; do printf "%s:" $J/$k.jar; done)
$T/kotlinc/kotlinc/bin/kotlinc -jvm-target 17 -nowarn -cp $CP -d $O $N/test/v13/ScrollFlicker.kt 2>&1 | grep -E "error" -A2
java -Dnj.assets=$N/assets -Djava.awt.headless=true -cp $O:$CP:$STD ir.nojum.calendar.test.v13.ScrollFlicker
