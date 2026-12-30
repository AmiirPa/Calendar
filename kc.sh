#!/bin/bash
# DEPS="core astro" kc.sh <name> <srcdirs...> : compile one module into build/jars/<name>.jar, cached by source hash. CP from earlier jars.
#   NJ_KC_CHECK=1 kc.sh ... : compile nothing; exit 0 only if the jar exists and was built from exactly these sources + dep jars
#   (used by build.sh to refuse dex/r8/pkg on a stale or missing jar). A failed compile deletes the jar and its hash, so a
#   later stage can never pick up a stale jar from an earlier, different source state.
set -e
export JAVA_OPTS="-Xmx3g -Xss4m"
T=${NJ_TOOLS:-/workspace/work/tools}; export JAVA_HOME=$T/jdk-17.0.21+9 PATH=$T/jdk-17.0.21+9/bin:$PATH
N=${NJ_ROOT:-$(cd "$(dirname "$0")" && pwd)}; B=${NJ_BUILD:-$N/build}; mkdir -p $B/jars $B/hash
AJ=$T/platform/android-36/android.jar; STD=$T/kotlinc/kotlinc/lib/kotlin-stdlib.jar
name=$1; shift
srcs=$(find "$@" -name "*.kt" | { if [ -n "$EXCLUDE" ]; then grep -v "$EXCLUDE"; else cat; fi; } | sort)
dep=""; for d in $DEPS; do dep="$dep$B/jars/$d.jar:"; done
# cache key: compiler version + the exact flags + android.jar + repo-relative source paths with their content + dependency jar
# contents (by module name) — independent of where the checkout lives, and invalidated by a kotlinc upgrade or a flag change
KFLAGS="-jvm-target 17 -nowarn -no-reflect -no-stdlib"
KVER=$(cat $T/kotlinc/kotlinc/build.txt 2>/dev/null || $T/kotlinc/kotlinc/bin/kotlinc -version 2>&1 | tail -1)
h=$( (echo "kotlinc=$KVER flags=$KFLAGS exclude=$EXCLUDE"; echo "android.jar=$(basename $(dirname $AJ)) $(md5sum < $AJ | cut -d' ' -f1)"
      for f in $srcs; do echo "$(realpath --relative-to="$N" "$f") $(md5sum < "$f" | cut -d' ' -f1)"; done
      for d in $DEPS; do echo "dep $d $(md5sum < $B/jars/$d.jar 2>/dev/null | cut -d' ' -f1)"; done) | md5sum | cut -d' ' -f1)
if [ -n "$NJ_KC_CHECK" ]; then
  if [ -f $B/jars/$name.jar ] && [ "$(cat $B/hash/$name 2>/dev/null)" == "$h" ]; then exit 0; fi
  echo "!! $name.jar is missing or stale (sources or dependency jars changed since it was built) — run ./build.sh $name"; exit 1
fi
for d in $DEPS; do [ -f $B/jars/$d.jar ] || { echo "!! [$name] dependency $d.jar missing — build it first"; exit 1; }; done
if [ -f $B/jars/$name.jar ] && [ "$(cat $B/hash/$name 2>/dev/null)" == "$h" ]; then echo "[$name] cached"; exit 0; fi
rm -f $B/hash/$name
rm -rf $B/cls_$name; mkdir -p $B/cls_$name
t0=$(date +%s)
set +e; $T/kotlinc/kotlinc/bin/kotlinc $KFLAGS -cp $AJ:$STD:$dep -d $B/cls_$name $srcs > $B/log_$name.raw 2>&1; rc=$?; set -e
grep -v "^warning" $B/log_$name.raw > $B/log_$name.txt || true
if [ $rc -ne 0 ] || grep -qE "error:|^ERROR|OutOfMemory|exception:" $B/log_$name.txt || [ -z "$(find $B/cls_$name -name "*.class" | head -1)" ]; then grep -A3 "error:" $B/log_$name.txt | head -60; grep -q "error:" $B/log_$name.txt || tail -20 $B/log_$name.txt; rm -f $B/jars/$name.jar $B/hash/$name; echo "[$name] FAILED (full log: $B/log_$name.txt)"; exit 1; fi
(cd $B/cls_$name && jar cf $B/jars/$name.jar .)
echo $h > $B/hash/$name; echo "[$name] built in $(( $(date +%s)-t0 ))s"
