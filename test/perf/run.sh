#!/bin/bash
# JVM home-screen frame-work harness (no device needed). Build the jars first: NJ_BUILD=... ./build.sh mods data gl ui feat feat9
# Usage: test/perf/run.sh <label> [kv=value ...]     e.g. test/perf/run.sh full ui.lite=false      (TRACE=1 / SEQ=1 for detail)
. "$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/../../nj_env.sh"   # NJ_ROOT + NJ_TOOLS, relative defaults
N=$(cd "$(dirname "$0")/../.." && pwd); T=$NJ_TOOLS; J=${NJ_BUILD:-$N/build}/jars; O=${TMPDIR:-/tmp}/njperf; mkdir -p $O
export JAVA_HOME=$T/jdk-17.0.21+9 PATH=$T/jdk-17.0.21+9/bin:$PATH
CP=$(ls $J/*.jar | grep -v "/app.jar\|/r.jar" | tr '\n' ':')
$T/kotlinc/kotlinc/bin/kotlinc -nowarn -cp $CP:$T/platform/android-34/android.jar $N/test/perf/HomePerf.kt -d $O/perf.jar 2>&1 | grep -v warning
java -Dnj.assets=$N/assets ${TRACE:+-Dtrace=1} ${SEQ:+-Dseq=1} -Djava.awt.headless=true -cp $CP:$O/perf.jar:$T/kotlinc/kotlinc/lib/kotlin-stdlib.jar njperf.HomePerfKt "$@"
