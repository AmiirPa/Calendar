#!/bin/bash
# v9 JVM preview: test/v9/run.sh <outdir> "<script>"
. "$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/../../nj_env.sh"   # NJ_ROOT + NJ_TOOLS, relative defaults
set -e
T=$NJ_TOOLS; export JAVA_HOME=$T/jdk-17.0.21+9 PATH=$T/jdk-17.0.21+9/bin:$PATH
N=${NJ_ROOT:-$(cd "$(dirname "$0")/../.." && pwd)}; B=${NJ_PREV:-/tmp/v9prev}; mkdir -p $B; J=${NJ_JARS:-${NJ_BUILD:-$N/build}/jars};   # v12.4: repo-relative (review N13)
export NJ_ROOT=$N; STD=$T/kotlinc/kotlinc/lib/kotlin-stdlib.jar
CP=$J/core.jar:$J/astro.jar:$J/cal.jar:$J/places.jar:$J/ikh.jar:$J/conv.jar:$J/data.jar:$J/gl.jar:$J/ui.jar:$J/feat.jar:$J/feat9.jar
if [ ! -f $B/c/ok ] || [ $N/test/v9/Shots.kt -nt $B/c/ok ] || [ $N/test/F/AwtG2.kt -nt $B/c/ok ]; then rm -rf $B/c; mkdir -p $B/c
$T/kotlinc/kotlinc/bin/kotlinc -jvm-target 17 -nowarn -cp $CP -d $B/c $N/test/F/AwtG2.kt $N/test/v9/Shots.kt $N/test/v12/SqlJvm.kt 2>&1 | grep -E "error" -A2 | head -20; touch $B/c/ok; fi
[ -n "$NJ_COMPILE_ONLY" ] && exit 0   # v12.4: gate.sh compiles once before its parallel runs
java -Djava.awt.headless=true ${NJ_JOPTS} ${NOCITY:+-Dnocity=1} ${EXP:+-Dexp=$EXP} ${CHECK:+-Dcheck=$CHECK} -Dnow=${NOW:-1795069800000} -cp $B/c:$CP:$STD:$T/sqlite-jdbc.jar ir.nojum.calendar.test.v9.Shots "$@"
