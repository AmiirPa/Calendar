#!/bin/bash
# Render v8 notification designs: test/notif/run.sh [outdir] [styles] [layouts]
. "$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/../../nj_env.sh"   # NJ_ROOT + NJ_TOOLS, relative defaults
set -e
T=$NJ_TOOLS; export JAVA_HOME=$T/jdk-17.0.21+9 PATH=$T/jdk-17.0.21+9/bin:$PATH
N=$NJ_ROOT; B=/tmp/notifbuild; mkdir -p $B; J=$N/build/jars; STD=$T/kotlinc/kotlinc/lib/kotlin-stdlib.jar
CP=$J/core.jar:$J/astro.jar:$J/cal.jar:$J/places.jar:$J/ikh.jar:$J/conv.jar:$J/data.jar:$J/gl.jar:$J/ui.jar
rm -rf $B/c; mkdir -p $B/c
$T/kotlinc/kotlinc/bin/kotlinc -jvm-target 17 -nowarn -cp $CP -d $B/c $N/test/F/AwtG2.kt $N/test/notif/NotifShots.kt 2>&1 | grep -E "error" -A2 | head -20
java -Djava.awt.headless=true -cp $B/c:$CP:$STD ir.nojum.calendar.test.notif.NotifShots "$@"
