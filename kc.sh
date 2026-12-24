#!/bin/bash
# DEPS="core astro" kc.sh <name> <srcdirs...> : compile one module into build/jars/<name>.jar, cached by source hash. CP from earlier jars.
# review 1-L12 (v13.1.4): warnings are shown (no -nowarn), the compiler's exit status decides failure, paths may contain spaces.
#   NJ_WERROR=1 additionally fails the module on any compiler warning.
. "$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/nj_env.sh"   # NJ_ROOT + NJ_TOOLS, relative defaults
set -e -o pipefail
export JAVA_OPTS="-Xmx3g -Xss4m"
T=$NJ_TOOLS; export JAVA_HOME=$T/jdk-17.0.21+9 PATH=$T/jdk-17.0.21+9/bin:$PATH
N=${NJ_ROOT:-$(cd "$(dirname "$0")" && pwd)}; B=${NJ_BUILD:-$N/build}; mkdir -p "$B/jars" "$B/hash"
AJ=${NJ_ANDROID_JAR:-$T/platform/android-36/android.jar}; STD=$T/kotlinc/kotlinc/lib/kotlin-stdlib.jar
[ -f "$AJ" ] || { echo "!! android.jar not found: $AJ (set NJ_ANDROID_JAR or install platform android-36 under $T/platform)"; exit 1; }
name=$1; shift
mapfile -t srcs < <(find "$@" -name "*.kt" | { if [ -n "$EXCLUDE" ]; then grep -v -- "$EXCLUDE"; else cat; fi; } | sort)
[ ${#srcs[@]} -gt 0 ] || { echo "[$name] no sources"; exit 1; }
dep=""; deps=(); for d in $DEPS; do dep="$dep$B/jars/$d.jar:"; deps+=("$B/jars/$d.jar"); done
h=$( (md5sum "${srcs[@]}"; [ ${#deps[@]} -eq 0 ] || md5sum "${deps[@]}"; echo "$AJ") | md5sum | cut -d' ' -f1)
if [ -f "$B/jars/$name.jar" ] && [ "$(cat "$B/hash/$name" 2>/dev/null)" == "$h" ]; then echo "[$name] cached"; exit 0; fi
rm -rf "$B/cls_$name"; mkdir -p "$B/cls_$name"; rm -f "$B/hash/$name"
t0=$(date +%s)
rc=0; "$T/kotlinc/kotlinc/bin/kotlinc" -jvm-target 17 -no-reflect -no-stdlib -cp "$AJ:$STD:$dep" -d "$B/cls_$name" "${srcs[@]}" > "$B/log_$name.txt" 2>&1 || rc=$?
nw=$(grep -c "^warning:\|: warning:" "$B/log_$name.txt" || true)
if [ $rc -ne 0 ] || grep -qE "error:|^ERROR|OutOfMemory|exception:" "$B/log_$name.txt" || [ -z "$(find "$B/cls_$name" -name "*.class" -print -quit)" ]; then
  grep -A3 "error:\|exception:\|OutOfMemory" "$B/log_$name.txt" | head -60 || true; rm -f "$B/jars/$name.jar"; echo "[$name] FAILED (kotlinc exit $rc)"; exit 1; fi
if [ "$nw" -gt 0 ]; then grep "warning:" "$B/log_$name.txt" | sed "s#^$N/##" | head -40 || true; echo "[$name] $nw warning(s) — full log $B/log_$name.txt"
  [ -z "$NJ_WERROR" ] || { rm -f "$B/jars/$name.jar"; echo "[$name] FAILED (NJ_WERROR set)"; exit 1; }; fi
(cd "$B/cls_$name" && jar cf "$B/jars/$name.jar" .)
echo "$h" > "$B/hash/$name"; echo "[$name] built in $(( $(date +%s)-t0 ))s"
