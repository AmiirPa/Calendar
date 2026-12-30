#!/bin/bash
# Feature pages JVM preview (owner: feature agent).
#   test/feat/preview.sh [specs]       compile gfx/ui/feat + harness against cached jars, render PNGs to test/feat/out
#   UI=1 test/feat/preview.sh          also recompile the cached gfx/ui+gfx/data jar (when the shell agent changed it)
#   NOCOMPILE=1 test/feat/preview.sh   only render
# Domain modules (core, astro, cal, places, ikh, conv) are taken from the shell's build/jars (copied to $B/jars),
# falling back to compiling them once.
set -e
NJ_ROOT=${NJ_ROOT:-$(cd "$(dirname "$0")/../.." && pwd)}; export NJ_ROOT   # repo root
T=${NJ_TOOLS:-/workspace/work/tools}; export JAVA_HOME=$T/jdk-17.0.21+9 PATH=$T/jdk-17.0.21+9/bin:$PATH
N=$NJ_ROOT; S=$N/src/main/java/ir/nojum/calendar; B=/tmp/featbuild; KC=$T/kotlinc/kotlinc/bin/kotlinc
STD=$T/kotlinc/kotlinc/lib/kotlin-stdlib.jar
mkdir -p $B/jars
if [ ! -f $B/jars/ikh.jar ]; then cp ${NJ_BUILD:-$N/build}/jars/*.jar $B/jars/ 2>/dev/null || true; fi
if [ ! -f $B/jars/ikh.jar ]; then mkdir -p $B/dom; $KC -jvm-target 17 -nowarn -d $B/dom $S/core $S/astro $S/cal $S/places $S/ikh $S/conv; (cd $B/dom && jar cf $B/jars/dom.jar .); fi
DCP=$(ls $B/jars/*.jar | tr '\n' ':')
export JAVA_OPTS="-Xmx2g"
# gfx/ui + gfx/data + gl come from the shell agent's build (build/jars/{ui,data,gl}.jar); only AwtG2 is compiled here.
if [ -n "$UI" ] || [ ! -d $B/awt/com ]; then mkdir -p $B/shell; cp ${NJ_BUILD:-$N/build}/jars/ui.jar ${NJ_BUILD:-$N/build}/jars/data.jar ${NJ_BUILD:-$N/build}/jars/gl.jar $B/shell/
  rm -rf $B/awt; mkdir -p $B/awt; $KC -jvm-target 17 -nowarn -cp $DCP:$B/shell/ui.jar:$B/shell/data.jar:$B/shell/gl.jar -d $B/awt $N/test/F/AwtG2.kt > $B/ui.log 2>&1 || { grep -E "error" -A2 $B/ui.log | head -30; exit 1; }; fi
UICP=$B/awt:$B/shell/ui.jar:$B/shell/data.jar:$B/shell/gl.jar
if [ -z "$NOCOMPILE" ]; then rm -rf $B/feat; mkdir -p $B/feat
  $KC -jvm-target 17 -nowarn -cp $DCP:$UICP -d $B/feat $S/gfx/ui/feat $N/test/feat/FeatPreview.kt $N/test/feat/FakeNet.kt $N/test/feat/WorldCalTest.kt > $B/feat.log 2>&1 || { grep -E "error:" -A2 $B/feat.log | head -60; exit 1; }; fi
mkdir -p $N/test/feat/out; OUTD=${OUTD:-$N/test/feat/out}
java -Xmx1g -Djava.awt.headless=true -cp $B/feat:$UICP:$DCP:$STD ir.nojum.calendar.test.feat.FeatPreview $OUTD "$@"
