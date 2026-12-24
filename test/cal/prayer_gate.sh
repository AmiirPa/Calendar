#!/bin/bash
# #63 prayer-time gate: compiles cal/ (engine) + PrayerGolden.kt and checks 166 440 official cells. Exit 0 = PASS.
. "$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/../../nj_env.sh"   # NJ_ROOT + NJ_TOOLS, relative defaults
set -e
T=$NJ_TOOLS; export JAVA_HOME=$T/jdk-17.0.21+9 PATH=$T/jdk-17.0.21+9/bin:$PATH
R=${NJ_ROOT:-$(cd "$(dirname "$0")/../.." && pwd)}; O=/tmp/nj_prayer_gate; rm -rf $O; mkdir -p $O
$T/kotlinc/kotlinc/bin/kotlinc -nowarn -jvm-target 17 $R/src/main/java/ir/nojum/calendar/core/Res.kt $R/src/main/java/ir/nojum/calendar/cal/*.kt $R/test/cal/PrayerGolden.kt $R/test/cal/PacificDay.kt -d $O 2>&1 | grep -v "^warning" || true
java -cp $O:$T/kotlinc/kotlinc/lib/kotlin-stdlib.jar PacificDayKt && java -cp $O:$T/kotlinc/kotlinc/lib/kotlin-stdlib.jar PrayerGoldenKt $R && touch $R/test/cal/prayer_gate.ok
