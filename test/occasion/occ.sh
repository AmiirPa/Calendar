#!/bin/bash
# JVM render harness for occasion scenes (#64/#66). Compiles ONLY the occasion package + AwtG2 against a snapshot of the
# built jars (never touches build/ or out/). Usage: test/occasion/occ.sh [all|<scene>…|days|sheet|bench|frames]
set -e
NJ_ROOT=${NJ_ROOT:-$(cd "$(dirname "$0")/../.." && pwd)}; export NJ_ROOT   # repo root
T=${NJ_TOOLS:-/workspace/work/tools}; export JAVA_HOME=$T/jdk-17.0.21+9 PATH=$T/jdk-17.0.21+9/bin:$PATH
N=$NJ_ROOT; J=${OCC_JARS:-/tmp/occjars}; STD=$T/kotlinc/kotlinc/lib/kotlin-stdlib.jar; O=/tmp/occ_cls
CP=$J/core.jar:$J/cal.jar:$J/astro.jar:$J/ui.jar
if [ -z "$NOCOMPILE" ]; then rm -rf $O; mkdir -p $O
  $T/kotlinc/kotlinc/bin/kotlinc -jvm-target 17 -nowarn -cp $CP -d $O $N/src/main/java/ir/nojum/calendar/gfx/ui/occasion $N/test/F/AwtG2.kt $N/test/occasion/OccShots.kt $EXTRA 2>&1 | grep -E "error" -A2 | head -40; fi
java -Xss8m -Djava.awt.headless=true -cp $O:$CP:$STD ir.nojum.calendar.test.occ.OccShots $N/v12shots/occasion "$@"
