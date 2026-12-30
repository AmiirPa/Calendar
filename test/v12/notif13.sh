#!/bin/bash
# JVM proof for the 12.0.11 date-notification engine. Usage: test/v12/notif13.sh [outdir]
set -e
NJ_ROOT=${NJ_ROOT:-$(cd "$(dirname "$0")/../.." && pwd)}; export NJ_ROOT   # repo root
T=${NJ_TOOLS:-/workspace/work/tools}; export JAVA_HOME=$T/jdk-17.0.21+9 PATH=$T/jdk-17.0.21+9/bin:$PATH
N=$NJ_ROOT; J=${NJ_JARS:-$N/build/jars}; STD=$T/kotlinc/kotlinc/lib/kotlin-stdlib.jar; O=/tmp/n13c; rm -rf $O; mkdir -p $O
CP=$J/core.jar:$J/astro.jar:$J/cal.jar:$J/places.jar:$J/ikh.jar:$J/conv.jar:$J/data.jar:$J/gl.jar:$J/ui.jar
$T/kotlinc/kotlinc/bin/kotlinc -jvm-target 17 -nowarn -cp $CP -d $O $N/test/F/AwtG2.kt $N/test/v12/Notif13Test.kt 2>&1 | grep -E "error" -A2 | head -30
java -Djava.awt.headless=true -cp $O:$CP:$STD ir.nojum.calendar.test.v12.Notif13Test ${1:-$N/v12shots/n1211}
