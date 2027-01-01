#!/bin/bash
# 13.2.3: user-visible strings gate over the rendered screens — see StringsGate.kt. $1 = report dir, $2 = "strict" (only the 13.2.3 screens).
T=${NJ_TOOLS:-/workspace/work/tools}; export JAVA_HOME=$T/jdk-17.0.21+9 PATH=$T/jdk-17.0.21+9/bin:$PATH
N=$(cd "$(dirname "$0")/../.." && pwd); export NJ_ROOT=$N; J=${NJ_BUILD:-$N/build}/jars; STD=$T/kotlinc/kotlinc/lib/kotlin-stdlib.jar; O=${TMPDIR:-/tmp}/stringsgate_bin; rm -rf $O; mkdir -p $O
CP=$(for k in core astro cal places ikh conv data gl ui feat feat9; do printf "%s:" $J/$k.jar; done)
$T/kotlinc/kotlinc/bin/kotlinc -jvm-target 17 -nowarn -cp $CP -d $O $N/test/F/AwtG2.kt $N/test/v12/SqlJvm.kt $N/test/ui/StringsGate.kt 2>&1 | grep -E "error" -A2
[ -f $O/ir/nojum/calendar/test/ui/StringsGate.class ] || { echo "!! gate did not compile"; exit 1; }
java -Xmx3g -Dnj.assets=$N/assets -Djava.awt.headless=true -cp $O:$CP:$STD:$T/sqlite-jdbc.jar ir.nojum.calendar.test.ui.StringsGate ${1:-/tmp/stringsgate} $2
