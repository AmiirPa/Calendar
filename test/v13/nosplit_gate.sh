#!/bin/bash
# v13.1.2 no-split text gate (dates / units never break across lines; no orphans). Needs built jars (NJ_BUILD).
. "$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/../../nj_env.sh"   # NJ_ROOT + NJ_TOOLS, relative defaults
N=$(cd "$(dirname "$0")/../.." && pwd); T=$NJ_TOOLS; J=${NJ_BUILD:-$N/build}/jars; O=${TMPDIR:-/tmp}/njnosplit; mkdir -p $O
export JAVA_HOME=$T/jdk-17.0.21+9 PATH=$T/jdk-17.0.21+9/bin:$PATH
CP=$(for j in core astro cal places ikh conv data gl ui; do echo -n "$J/$j.jar:"; done)
$T/kotlinc/kotlinc/bin/kotlinc -jvm-target 17 -nowarn -cp $CP:$T/platform/android-34/android.jar $N/test/F/AwtG2.kt $N/test/v13/NoSplitGate.kt -d $O/ns.jar 2>&1 | grep -E "error" -A2 | head
java -Djava.awt.headless=true -DNJ_ROOT=$N -cp $CP:$O/ns.jar:$T/kotlinc/kotlinc/lib/kotlin-stdlib.jar njnosplit.NoSplitGateKt
