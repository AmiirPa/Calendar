#!/bin/bash
# JVM per-frame CPU harness for the 3D sky / solar scenes. Build jars first (NJ_BUILD=... ./build.sh mods data gl).
. "$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/../../nj_env.sh"   # NJ_ROOT + NJ_TOOLS, relative defaults
N=$(cd "$(dirname "$0")/../.." && pwd); T=$NJ_TOOLS; J=${NJ_BUILD:-$N/build}/jars; O=${TMPDIR:-/tmp}/njsky; mkdir -p $O
export JAVA_HOME=$T/jdk-17.0.21+9 PATH=$T/jdk-17.0.21+9/bin:$PATH
CP=$(for j in core astro cal places ikh conv data gl; do echo -n "$J/$j.jar:"; done)
$T/kotlinc/kotlinc/bin/kotlinc -nowarn -cp $CP:$T/platform/android-34/android.jar $N/test/v13/SkyPerf.kt -d $O/sky.jar 2>&1 | grep -v warning
java -Dnj.assets=$N/assets -Djava.awt.headless=true -cp $CP:$O/sky.jar:$T/kotlinc/kotlinc/lib/kotlin-stdlib.jar njsky.SkyPerfKt "$@"
