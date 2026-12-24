#!/bin/bash
# v13.2 size gate. Needs a built APK ($NJ_BUILD/aligned.apk from `./build.sh zop` or pkg's aligned.apk) and core.jar.
#  (NJ_BENCH=1 adds decode-time figures: NJLZ vs inflate on this JVM)
#  1. NjlzCheck: every NJLZ entry IN THE APK decodes (core/Lzma.kt) to the repo file's exact bytes (SHA-256); corruption is rejected.
#  2. ResApkCheck: every repo asset read through Res.open from the APK (as on the phone) equals the repo file.
#  3. apk_identity.py: every APK entry equals its source (repo asset / staged .lz / base.apk), required entries stored + aligned.
. "$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/../../nj_env.sh"   # NJ_ROOT + NJ_TOOLS, relative defaults
set -e -o pipefail
T=$NJ_TOOLS; export JAVA_HOME=$T/jdk-17.0.21+9 PATH=$T/jdk-17.0.21+9/bin:$PATH
N=${NJ_ROOT:-$(cd "$(dirname "$0")/../.." && pwd)}; B=${NJ_BUILD:-$N/build}; K=$T/kotlinc/kotlinc; O=/tmp/njlz_gate; rm -rf $O; mkdir -p $O/x
APK=${1:-$B/aligned.apk}; [ -f "$APK" ] || { echo "!! $APK missing — run ./build.sh zop"; exit 1; }
$K/bin/kotlinc -jvm-target 17 -nowarn -cp $B/jars/core.jar -d $O $N/test/size/NjlzCheck.kt $N/test/size/ResApkCheck.kt 2>&1 | grep -E "error" -A2 && exit 1
args=()
while IFS=$'\t' read -r src shipped raw pk h; do
  (cd $O/x && unzip -q -o "$APK" "assets/$shipped")
  if [[ "$src" == *.gz && "$shipped" != "$src.lz" ]]; then gzip -dc "$N/assets/$src" > "$O/x/orig_$(basename $src .gz)"; args+=("$O/x/orig_$(basename $src .gz)" "$O/x/assets/$shipped")
  else args+=("$N/assets/$src" "$O/x/assets/$shipped"); fi
done < $B/njlz_manifest.tsv
java -Xmx2g -cp $O:$B/jars/core.jar:$K/lib/kotlin-stdlib.jar NjlzCheckKt "${args[@]}" ${NJ_BENCH:+--bench}
java -Xmx2g -cp $O:$B/jars/core.jar:$K/lib/kotlin-stdlib.jar ResApkCheckKt "$APK" $N/assets v121/occ_extra.tsv.gz=v121/occ_extra.tsv
python3 $N/test/size/apk_identity.py "$APK" $N $B
# 4. the readers changed for NJLZ (ExtraOccData via occ_extra.tsv(.lz), QuranData) parse the same rows/text from the APK as from the repo
J=$B/jars; CP=$J/core.jar:$J/astro.jar:$J/cal.jar:$J/places.jar:$J/ikh.jar:$J/conv.jar:$J/data.jar:$J/gl.jar:$J/ui.jar:$J/feat.jar:$J/feat9.jar
$K/bin/kotlinc -jvm-target 17 -nowarn -cp $CP -d $O/oes $N/test/size/OccExtraSame.kt 2>&1 | grep -E "error" -A2 && exit 1
r1=$(cd $N && java -Djava.awt.headless=true -cp $O/oes:$CP:$K/lib/kotlin-stdlib.jar OccExtraSameKt repo)
r2=$(cd $N && java -Djava.awt.headless=true -cp $O/oes:$CP:$K/lib/kotlin-stdlib.jar OccExtraSameKt apk "$APK")
echo "repo: $r1"; echo "apk:  $r2"; [ "$r1" == "$r2" ] || { echo "!! parsed data differs"; exit 1; }
echo "njlz/size gate: PASS"
