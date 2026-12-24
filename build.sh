#!/bin/bash
# Staged, cached APK build (no Gradle). Each stage < 120 s. Usage: ./build.sh [stage...]
#   stages: mods (pure modules) data gl ui feat feat9 res app dex|r8 pkg   (default: all, in order; cached stages are skipped)
#   v13.2 size: `res` packs the APK's assets first (tools/size/stage_assets.py → $B/assets_apk: the files in tools/size/njlz_list.txt
#   as NJLZ «name.lz», everything else unchanged, cached); `pkg` recompresses the zip with Zopfli (tools/size/repack.py, same bytes
#   inside, cached; `zop` warms that cache on its own when the first run needs more than one stage's time).
#   v12.4: r8 = shrunk dex (unused Kotlin-stdlib code dropped, app classes kept whole; android/r8-rules.pro), the default instead of dex
#   review 1-L12/1-M9 (v13.1.4): every stage that fails stops the build (exit 1) — no stale jar is ever kept or packaged.
#   review 1-H4 (v13.1.4): compiled against android-36 and targetSdk 36 (Google Play: new apps and updates must target API 36
#   from 31 Aug 2026). NJ_ANDROID_JAR overrides the platform jar.
#   review 1-L-B1 (v13.1.4): versionName/versionCode come from ./VERSION; a versionCode below the newest release tag is refused.
. "$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/nj_env.sh"   # NJ_ROOT + NJ_TOOLS, relative defaults
set -e -o pipefail
T=$NJ_TOOLS; export JAVA_HOME=$T/jdk-17.0.21+9 PATH=$T/jdk-17.0.21+9/bin:$PATH
N=${NJ_ROOT:-$(cd "$(dirname "$0")" && pwd)}; B=${NJ_BUILD:-$N/build}; S=$N/src/main/java/ir/nojum/calendar
SDK=36; MIN_SDK=26
export NJ_ANDROID_JAR=${NJ_ANDROID_JAR:-$T/platform/android-$SDK/android.jar}; AJ=$NJ_ANDROID_JAR
if [ ! -f "$AJ" ]; then echo "!! $AJ missing — install SDK Platform $SDK (https://dl.google.com/android/repository/platform-36_r02.zip," \
  "sha1 2c1a80dd4d9f7d0e6dd336ec603d9b5c55a6f576) as $T/platform/android-$SDK, or set NJ_ANDROID_JAR"; exit 1; fi
# d8/R8/apksigner: the newest build-tools jars available (build-tools 36 reads the android-36 class files)
BT=$T/bt36/android-16; [ -f $BT/lib/d8.jar ] || BT=$T/bt/android-14
ST=$T/sdk-tools/build-tools; STD=$T/kotlinc/kotlinc/lib/kotlin-stdlib.jar
OUT=$N/out; mkdir -p $B/jars $OUT
read -r VN0 VC0 < $N/VERSION; VC=${VC:-$VC0}; VN=${VN:-$VN0}
# no downgrade: the newest vX.Y.Z tag maps to X*100+Y*10+Z (13.1.3 → 1313, the scheme every release used)
TOPVC=$(git -C $N tag -l 'v[0-9]*' 2>/dev/null | sed -n 's/^v\([0-9]*\)\.\([0-9]\)\.\([0-9]\)$/\1 \2 \3/p' | awk '{print $1*100+$2*10+$3}' | sort -n | tail -1 || true)
if [ -n "$TOPVC" ] && [ "$VC" -lt "$TOPVC" ] && [ -z "$NJ_ALLOW_DOWNGRADE" ]; then
  echo "!! versionCode $VC is below the newest release ($TOPVC) — it could not be installed over it (bump ./VERSION or set VC)"; exit 1; fi
stages=${@:-mods data gl ui feat feat9 res app r8 pkg}
# v13.2 size: assemble base.apk + classes.dex, Zopfli-recompress (byte-identical entries), zipalign → $B/aligned.apk
assemble() {
  cp $B/base.apk $B/unaligned.apk
  (cd $B/dexout && zip -q -j $B/unaligned.apk classes*.dex)
  rc=0; python3 $N/tools/size/repack.py $B/unaligned.apk $B/repacked.apk $B/zop_cache || rc=$?
  if [ $rc -eq 3 ]; then echo "!! zopfli cache incomplete — APK written with zlib for the rest (run ./build.sh zop, then pkg, for the smallest APK)"
  elif [ $rc -ne 0 ]; then echo "!! repack failed"; exit 1; fi
  $ST/zipalign -f -p 4 $B/repacked.apk $B/aligned.apk
  $ST/zipalign -c -p 4 $B/aligned.apk > /dev/null || { echo "!! zipalign check failed"; exit 1; }
}
for st in $stages; do case $st in
mods) DEPS="" $N/kc.sh core $S/core
      for m in astro cal places ikh conv; do DEPS="core" $N/kc.sh $m $S/$m; done ;;
data) DEPS="core astro cal places ikh conv" $N/kc.sh data $S/gfx/data ;;
gl)   DEPS="core astro cal places ikh conv data" $N/kc.sh gl $S/gfx/gl ;;
ui)   EXCLUDE="/gfx/ui/feat" DEPS="core astro cal places ikh conv data gl" $N/kc.sh ui $S/gfx/ui ;;
feat) # feature pages; review 1-M9: a failing page set stops the build (never an APK from a stale feat.jar)
      DEPS="core astro cal places ikh conv data gl ui" $N/kc.sh feat $S/gfx/ui/feat || { echo "!! feat failed"; exit 1; } ;;
feat9) # v9 pages (separate unit → faster rebuilds)
      DEPS="core astro cal places ikh conv data gl ui feat" $N/kc.sh feat9 $S/gfx/ui/feat9 || { echo "!! feat9 failed"; exit 1; } ;;
app)  DEPS="core astro cal places ikh conv data gl ui feat feat9 r" $N/kc.sh app $S/app ;;
dex)  # one dex per jar (cached) then merge
      mkdir -p $B/dex
      for j in core astro cal places ikh conv data gl ui feat feat9 r app; do
        [ -f $B/jars/$j.jar ] || { rm -f $B/dex/$j.zip; continue; }
        if [ ! -f $B/dex/$j.zip ] || [ $B/jars/$j.jar -nt $B/dex/$j.zip ]; then
          java -cp $BT/lib/d8.jar com.android.tools.r8.D8 --release --min-api $MIN_SDK --lib $AJ --classpath $STD $(for k in core astro cal places ikh conv data gl ui feat feat9 r app; do [ $k != $j ] && [ -f $B/jars/$k.jar ] && echo "--classpath $B/jars/$k.jar"; done) --output $B/dex/$j.zip $B/jars/$j.jar; echo "[dex $j]"; fi
      done
      if [ ! -f $B/dex/stdlib.zip ]; then java -cp $BT/lib/d8.jar com.android.tools.r8.D8 --release --min-api $MIN_SDK --lib $AJ --output $B/dex/stdlib.zip $STD; echo "[dex stdlib]"; fi
      rm -rf $B/dexout; mkdir -p $B/dexout
      java -cp $BT/lib/d8.jar com.android.tools.r8.D8 --release --min-api $MIN_SDK --lib $AJ --output $B/dexout $B/dex/*.zip
      ls -la $B/dexout ;;
r8)   # v12.4 size: R8 shrinking only (-dontobfuscate -dontoptimize, every ir.nojum.calendar class kept) → classes.dex ≈ 4.0 MB instead of 6.5 MB
      # review 1-L12: R8's exit status counts and its warnings are shown (log in $B/log_r8.txt)
      rm -rf $B/dexout; mkdir -p $B/dexout
      ins=(); for k in core astro cal places ikh conv data gl ui feat feat9 r app; do [ -f $B/jars/$k.jar ] || { echo "!! r8: $k.jar missing — build stage $k first"; exit 1; }; ins+=($B/jars/$k.jar); done
      rc=0; java -Xmx3g -cp $BT/lib/d8.jar com.android.tools.r8.R8 --release --min-api $MIN_SDK --lib $AJ --pg-conf $N/android/r8-rules.pro --output $B/dexout \
        "${ins[@]}" $STD > $B/log_r8.txt 2>&1 || rc=$?
      grep -v -i "kotlin.metadata\|kotlin metadata\|MANIFEST.MF\|^$\|Should never be called" $B/log_r8.txt | head -40 || true
      [ $rc -eq 0 ] || { echo "!! r8 failed (exit $rc)"; exit 1; }
      rm -rf $B/dexout/META-INF $B/dexout/kotlin
      [ -f $B/dexout/classes.dex ] || { echo "!! r8 produced no classes.dex"; exit 1; }
      ls -la $B/dexout ;;
res)  rm -rf $B/res $B/gen; mkdir -p $B/res $B/gen   # v12.2: gen cleared too (a renamed package left a stale R.java)
      python3 $N/tools/size/stage_assets.py $N/assets $B/assets_apk $B/njlz_cache || { echo "!! asset staging failed"; exit 1; }
      $ST/aapt2 compile --dir $N/res -o $B/res/res.zip
      # v13.2 size: fonts are no longer stored (-0 ttf dropped): Typeface.createFromAsset / res fonts read compressed entries into a
      # buffer (≈ 1.2 MB of fonts → ≈ 0.6 MB in the APK); audio stays stored for openFd(), images are already compressed
      $ST/aapt2 link -o $B/base.apk -I $AJ --manifest $N/android/AndroidManifest.xml -A $B/assets_apk \
        --min-sdk-version $MIN_SDK --target-sdk-version $SDK --version-code $VC --version-name $VN \
        --java $B/gen --auto-add-overlay -0 jpg -0 png -0 webp -0 opus -0 ogg -0 mp3 -0 gz -0 lz $B/res/res.zip
      # v12.0.11 (item 38): bin/db/sqlite are DEFLATED in the APK — every one is read through AssetManager.open() streams
      # (PlaceDb/Data12/Res read whole files; Sql12Android copies the DBs to files/ once per versionCode). Only the adhan audio is
      # opened with openFd() (MediaPlayer) and stays stored, as do already-compressed images (fonts are deflated since v13.2).
      rm -rf $B/cls_r; mkdir -p $B/cls_r; rm -f $B/jars/r.jar   # review 1-L12: a javac failure stops the build
      javac --release 8 -classpath $AJ -d $B/cls_r $(find $B/gen -name "*.java") || { echo "!! res: javac R.java failed"; exit 1; }
      (cd $B/cls_r && jar cf $B/jars/r.jar .)
      echo "[res] ok" ;;
zop)  # v13.2 size: warm the Zopfli cache (repeat until it says complete); the APK it leaves in $B/aligned.apk is unsigned
      assemble ;;
pkg)  # v10 gates: Quran integrity + overlap/ellipsis/fit checker must have passed on the CURRENT ui/feat jars
      python3 $N/test/quran/checksum.py > /dev/null || { echo "!! Quran checksum test FAILED"; exit 1; }
      # v12.0.13: prayer-time golden gate (#63) must have passed on the current cal/ sources; widget (#81) + battery (#83) static gates
      if [ ! -f $N/test/cal/prayer_gate.ok ] || [ -n "$(find $S/cal -name '*.kt' -newer $N/test/cal/prayer_gate.ok)" ]; then echo "!! prayer gate not passed for current cal/ — run test/cal/prayer_gate.sh"; exit 1; fi
      python3 $N/test/v12/widget_gate.py || { echo "!! widget gate FAILED"; exit 1; }
      python3 $N/test/v12/battery_gate.py || { echo "!! battery gate FAILED"; exit 1; }
      if [ -z "$SKIP_GATE" ] && { [ ! -f $N/test/v10/gate.ok ] || [ $B/jars/feat.jar -nt $N/test/v10/gate.ok ] || [ $B/jars/ui.jar -nt $N/test/v10/gate.ok ]; }; then
        echo "!! overlap/ellipsis gate has not passed for these jars — run test/v10/gate.sh"; exit 1; fi
      assemble
      # v13.2 size: every APK entry byte-identical to its source, every NJLZ asset decodes to the repo file (test/size/njlz_gate.sh)
      NJ_BUILD=$B $N/test/size/njlz_gate.sh $B/aligned.apk || { echo "!! size/identity gate FAILED"; exit 1; }
      # review C1 (v12.2): no generated keys, no passwords in source. Passwords come from the environment
      # (NJ_KS_PASS / NJ_KEY_PASS), loaded from the untracked keys/signing.env if present. Missing keystore = hard failure,
      # because an APK signed with a fresh key cannot update the installed app.
      KS=${NJ_KEYSTORE:-$N/keys/nojum.jks}
      [ -f $N/keys/signing.env ] && . $N/keys/signing.env
      if [ ! -f "$KS" ]; then echo "!! keystore $KS missing — refusing to sign (see docs/SIGNING.md)"; exit 1; fi
      if [ -z "$NJ_KS_PASS" ] || [ -z "$NJ_KEY_PASS" ]; then echo "!! NJ_KS_PASS / NJ_KEY_PASS not set (keys/signing.env) — refusing to sign"; exit 1; fi
      export NJ_KS_PASS NJ_KEY_PASS
      java -jar $BT/lib/apksigner.jar sign --ks "$KS" --ks-pass env:NJ_KS_PASS --key-pass env:NJ_KEY_PASS --ks-key-alias ${NJ_KEY_ALIAS:-nojum} --v1-signing-enabled true --v2-signing-enabled true --v3-signing-enabled true --out $OUT/nojum.apk $B/aligned.apk
      java -jar $BT/lib/apksigner.jar verify --verbose $OUT/nojum.apk > $B/verify.txt || { echo "!! apksigner verify failed"; cat $B/verify.txt; exit 1; }; head -6 $B/verify.txt
      ls -la $OUT/nojum.apk ;;
*) echo "unknown stage $st"; exit 1 ;;
esac; done
