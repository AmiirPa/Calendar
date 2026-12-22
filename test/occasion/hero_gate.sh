#!/bin/bash
# v13.1.4 hero gate (owner reports 1 Dey 1405): Yalda ends at sunrise of 1 Dey; the home hero keeps animating at default
# settings after 60 s idle; every scene moves. Compiles the occasion package + Node/Motion sources + AwtG2 + the test against
# the built jars (NJ_BUILD/jars, or OCC_JARS). Exit 0 = PASS.
set -e -o pipefail
T=${NJ_TOOLS:-/workspace/work/tools}; export JAVA_HOME=$T/jdk-17.0.21+9 PATH=$T/jdk-17.0.21+9/bin:$PATH
N=$(cd "$(dirname "$0")/../.." && pwd); J=${OCC_JARS:-${NJ_BUILD:-$N/build}/jars}; STD=$T/kotlinc/kotlinc/lib/kotlin-stdlib.jar; O=/tmp/herogate_cls
CP=$J/core.jar:$J/cal.jar:$J/astro.jar:$J/places.jar:$J/ikh.jar:$J/conv.jar:$J/data.jar:$J/gl.jar:$J/ui.jar
S=$N/src/main/java/ir/nojum/calendar/gfx/ui
rm -rf $O; mkdir -p $O
$T/kotlinc/kotlinc/bin/kotlinc -jvm-target 17 -nowarn -cp $CP -d $O $S/occasion $S/Node.kt $S/Motion.kt $N/test/F/AwtG2.kt $N/test/occasion/OccShots.kt $N/test/occasion/HeroMotionTest.kt 2>&1 | grep -E "error" -A2 | head -40 || true
java -Xss8m -Djava.awt.headless=true -cp $O:$CP:$STD ir.nojum.calendar.test.occ.HeroMotionTest
