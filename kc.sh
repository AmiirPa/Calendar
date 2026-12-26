#!/bin/bash
# DEPS="core astro" kc.sh <name> <srcdirs...> : compile one module into build/jars/<name>.jar, cached by source hash. CP from earlier jars.
set -e
export JAVA_OPTS="-Xmx3g -Xss4m"
T=${NJ_TOOLS:-/workspace/work/tools}; export JAVA_HOME=$T/jdk-17.0.21+9 PATH=$T/jdk-17.0.21+9/bin:$PATH
N=${NJ_ROOT:-$(cd "$(dirname "$0")" && pwd)}; B=${NJ_BUILD:-$N/build}; mkdir -p $B/jars $B/hash
AJ=$T/platform/android-36/android.jar; STD=$T/kotlinc/kotlinc/lib/kotlin-stdlib.jar
name=$1; shift
srcs=$(find "$@" -name "*.kt" | { if [ -n "$EXCLUDE" ]; then grep -v "$EXCLUDE"; else cat; fi; } | sort)
dep=""; for d in $DEPS; do dep="$dep$B/jars/$d.jar:"; done
h=$( (echo "$AJ"; for f in $srcs; do md5sum $f; done; for j in ${dep//:/ }; do md5sum $j; done) | md5sum | cut -d' ' -f1)
if [ -f $B/jars/$name.jar ] && [ "$(cat $B/hash/$name 2>/dev/null)" == "$h" ]; then echo "[$name] cached"; exit 0; fi
rm -rf $B/cls_$name; mkdir -p $B/cls_$name
t0=$(date +%s)
$T/kotlinc/kotlinc/bin/kotlinc -jvm-target 17 -nowarn -no-reflect -no-stdlib -cp $AJ:$STD:$dep -d $B/cls_$name $srcs 2>&1 | grep -v "^warning" > $B/log_$name.txt || true
if grep -qE "error:|^ERROR|OutOfMemory|exception:" $B/log_$name.txt || [ -z "$(find $B/cls_$name -name "*.class" | head -1)" ]; then grep -A3 "error:" $B/log_$name.txt | head -60; echo "[$name] FAILED"; exit 1; fi
(cd $B/cls_$name && jar cf $B/jars/$name.jar .)
echo $h > $B/hash/$name; echo "[$name] built in $(( $(date +%s)-t0 ))s"
