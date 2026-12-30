#!/bin/bash
# JVM preview with real providers, against the build jars. Usage: test/app/preview.sh [outDir] [script]
NJ_ROOT=${NJ_ROOT:-$(cd "$(dirname "$0")/../.." && pwd)}; export NJ_ROOT   # repo root
T=${NJ_TOOLS:-/workspace/work/tools}; export JAVA_HOME=$T/jdk-17.0.21+9; N=$NJ_ROOT; B=${NJ_BUILD:-$N/build}/jars; STD=$T/kotlinc/kotlinc/lib/kotlin-stdlib.jar
CP=$B/core.jar:$B/astro.jar:$B/cal.jar:$B/places.jar:$B/ikh.jar:$B/conv.jar:$B/data.jar:$B/gl.jar:$B/ui.jar:$B/feat.jar:$STD:$T/platform/android-34/android.jar
O=/tmp/njapp_prev; if [ -z "$NOCOMPILE" ]; then rm -rf $O; mkdir -p $O; $T/kotlinc/kotlinc/bin/kotlinc -jvm-target 17 -nowarn -cp $CP -d $O $N/test/F/AwtG2.kt $N/test/app/PreviewApp.kt 2>&1 | grep -A2 error && exit 1; fi
$JAVA_HOME/bin/java -Djava.awt.headless=true -cp $O:$CP ir.nojum.calendar.test.app.PreviewApp "${1:-$N/test/app/out}" "$2"
