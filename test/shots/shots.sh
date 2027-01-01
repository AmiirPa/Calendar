#!/bin/bash
# 13.2.3: renders the review screenshot set (see Shots.kt) into $1 (default /workspace/work/shots-<version>). Needs the compiled jars.
T=${NJ_TOOLS:-/workspace/work/tools}; export JAVA_HOME=$T/jdk-17.0.21+9 PATH=$T/jdk-17.0.21+9/bin:$PATH
N=$(cd "$(dirname "$0")/../.." && pwd); J=${NJ_BUILD:-$N/build}/jars; STD=$T/kotlinc/kotlinc/lib/kotlin-stdlib.jar; O=${TMPDIR:-/tmp}/shotsbin
export NJ_ROOT=$N; OUT=${1:-/workspace/work/shots}; CP=$(for k in core astro cal places ikh conv data gl ui feat feat9; do printf "%s:" $J/$k.jar; done)
if [ -z "$NJ_SHOTS_NOCOMPILE" ]; then rm -rf $O; mkdir -p $O
  $T/kotlinc/kotlinc/bin/kotlinc -jvm-target 17 -nowarn -cp $CP -d $O $N/test/F/AwtG2.kt $N/test/v12/SqlJvm.kt $N/test/shots/Shots.kt 2>&1 | grep -E "error" -A2; fi
java -Xmx3g -Dnj.assets=$N/assets -Djava.awt.headless=true -cp $O:$CP:$STD:$T/sqlite-jdbc.jar ir.nojum.calendar.test.shots.Shots $OUT ${2:-all} $3
