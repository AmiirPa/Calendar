#!/bin/bash
# Staged, cached APK build (no Gradle). Each stage < 120 s. Usage: ./build.sh [stage...]
#   stages: mods (pure modules) data gl ui feat feat9 res app r8|dex pkg   (default: all, in order; cached stages are skipped)
#   env: NJ_TOOLS (toolchain, see README.md), NJ_ROOT (repo), NJ_BUILD (build dir, default $NJ_ROOT/build). Any failure exits non-zero.
#   v12.4: r8 = shrunk dex (unused Kotlin-stdlib code dropped, app classes kept whole; android/r8-rules.pro), the default instead of dex
set -e
T=${NJ_TOOLS:-/workspace/work/tools}; export JAVA_HOME=$T/jdk-17.0.21+9 PATH=$T/jdk-17.0.21+9/bin:$PATH
N=${NJ_ROOT:-$(cd "$(dirname "$0")" && pwd)}; B=${NJ_BUILD:-$N/build}; S=$N/src/main/java/ir/nojum/calendar
AJ=$T/platform/android-36/android.jar; BT=${NJ_BT:-$T/bt/android-16}; ST=$T/sdk-tools/build-tools; STD=$T/kotlinc/kotlinc/lib/kotlin-stdlib.jar   # bt/android-16 = build-tools 36.0.0 (d8.jar, apksigner.jar)
OUT=$N/out; mkdir -p $B $OUT
VC=${VC:-1320}; VN=${VN:-13.2.0}   # v13.2.0 (13.1.7 was 1317, 13.1.6 1316) (v13.0.0 was 1300, v12.4.0 1240)
stages=${@:-mods data gl ui feat feat9 res app r8 pkg}
MODS="core astro cal places ikh conv data gl ui feat feat9 r app"   # every jar that goes into the dex, in dependency order
# kc <module> [extra env]: compile one Kotlin module with its fixed deps/sources (single source of truth for build + checks)
kc() { case $1 in
  core)  DEPS="" $N/kc.sh core $S/core ;;
  astro|cal|places|ikh|conv) DEPS="core" $N/kc.sh $1 $S/$1 ;;
  data)  DEPS="core astro cal places ikh conv" $N/kc.sh data $S/gfx/data ;;
  gl)    DEPS="core astro cal places ikh conv data" $N/kc.sh gl $S/gfx/gl ;;
  ui)    EXCLUDE="/gfx/ui/feat" DEPS="core astro cal places ikh conv data gl" $N/kc.sh ui $S/gfx/ui ;;
  feat)  DEPS="core astro cal places ikh conv data gl ui" $N/kc.sh feat $S/gfx/ui/feat ;;
  feat9) DEPS="core astro cal places ikh conv data gl ui feat" $N/kc.sh feat9 $S/gfx/ui/feat9 ;;
  app)   DEPS="core astro cal places ikh conv data gl ui feat feat9 r" $N/kc.sh app $S/app ;;
  *) echo "kc: unknown module $1"; return 1 ;;
esac; }
# require_jars: every module jar must exist AND match the current sources (kc.sh hash) — no silent skipping, no stale jars
require_jars() { local m bad=0
  for m in $MODS; do
    if [ "$m" = r ]; then [ -f $B/jars/r.jar ] || { echo "!! r.jar missing — run ./build.sh res"; bad=1; }; continue; fi
    NJ_KC_CHECK=1 kc $m || bad=1
  done
  [ $bad -eq 0 ] || { echo "!! refusing to $1 with missing/stale module jars"; exit 1; }; }
for st in $stages; do case $st in
mods) for m in core astro cal places ikh conv; do kc $m; done ;;
data|gl|ui) kc $st ;;
feat) # feature pages: a compile failure FAILS the build (kc.sh deletes the broken module's jar, so no stale feat.jar can be packaged)
      kc feat || { echo "!! feat failed to compile"; exit 1; } ;;
feat9) # v9 pages (separate unit → faster rebuilds); a compile failure fails the build
      kc feat9 || { echo "!! feat9 failed to compile"; exit 1; } ;;
app)  kc app ;;
dex)  # one dex per jar (cached) then merge
      require_jars dex
      mkdir -p $B/dex
      for j in $MODS; do
        if [ ! -f $B/dex/$j.zip ] || [ $B/jars/$j.jar -nt $B/dex/$j.zip ]; then
          java -cp $BT/lib/d8.jar com.android.tools.r8.D8 --release --min-api 26 --lib $AJ --classpath $STD $(for k in $MODS; do [ $k != $j ] && echo "--classpath $B/jars/$k.jar"; done) --output $B/dex/$j.zip $B/jars/$j.jar; echo "[dex $j]"; fi
      done
      if [ ! -f $B/dex/stdlib.zip ]; then java -cp $BT/lib/d8.jar com.android.tools.r8.D8 --release --min-api 26 --lib $AJ --output $B/dex/stdlib.zip $STD; echo "[dex stdlib]"; fi
      rm -rf $B/dexout; mkdir -p $B/dexout
      java -cp $BT/lib/d8.jar com.android.tools.r8.D8 --release --min-api 26 --lib $AJ --output $B/dexout $B/dex/*.zip
      ls -la $B/dexout ;;
r8)   # v12.4 size: R8 shrinking; v13.1.6: + optimisation and stdlib-only renaming (every ir.nojum.calendar class kept by name) — see android/r8-rules.pro
      require_jars r8
      rm -rf $B/dexout; mkdir -p $B/dexout
      java -Xmx3g -cp $BT/lib/d8.jar com.android.tools.r8.R8 --release --min-api 26 --lib $AJ --pg-conf $N/android/r8-rules.pro --pg-map-output $B/mapping.txt --output $B/dexout \
        $(for k in $MODS; do echo $B/jars/$k.jar; done) $STD 2>&1 | grep -v -i "kotlin.metadata\|kotlin metadata\|MANIFEST.MF\|^$\|Should never be called" | head -20 || true
      rm -rf $B/dexout/META-INF $B/dexout/kotlin
      [ -f $B/dexout/classes.dex ] || { echo "!! r8 produced no classes.dex"; exit 1; }
      ls -la $B/dexout ;;
res)  rm -rf $B/res $B/gen; mkdir -p $B/res $B/gen   # v12.2: gen cleared too (a renamed package left a stale R.java)
      $ST/aapt2 compile --dir $N/res -o $B/res/res.zip
      $ST/aapt2 link -o $B/base.apk -I $AJ --manifest $N/android/AndroidManifest.xml -A $N/assets \
        --min-sdk-version 26 --target-sdk-version 36 --version-code $VC --version-name $VN \
        --java $B/gen --auto-add-overlay -0 lzma -0 jpg -0 png -0 webp -0 ttf -0 opus -0 ogg -0 mp3 $B/res/res.zip
      # v12.0.11 (item 38): bin/db/sqlite are DEFLATED in the APK — every one is read through AssetManager.open() streams
      # (PlaceDb/Data12/Res read whole files; Sql12Android copies the DBs to files/ once per versionCode). Only the adhan audio is
      # opened with openFd() (MediaPlayer) and stays stored, as do already-compressed images and fonts.
      rm -rf $B/cls_r; mkdir -p $B/cls_r $B/jars; rm -f $B/jars/r.jar
      javac -nowarn -source 8 -target 8 -bootclasspath $AJ -d $B/cls_r $(find $B/gen -name "*.java") > $B/log_r.txt 2>&1 || { grep -v warning $B/log_r.txt; echo "!! R.java failed to compile"; exit 1; }
      (cd $B/cls_r && jar cf $B/jars/r.jar .)
      echo "[res] ok" ;;
pkg)  # v10 gates: Quran integrity + overlap/ellipsis/fit checker must have passed on the CURRENT ui/feat jars
      python3 $N/test/quran/checksum.py > /dev/null || { echo "!! Quran checksum test FAILED"; exit 1; }
      # v12.0.13: prayer-time golden gate (#63) must have passed on the current cal/ sources; widget (#81) + battery (#83) static gates
      if [ ! -f $N/test/cal/prayer_gate.ok ] || [ -n "$(find $S/cal -name '*.kt' -newer $N/test/cal/prayer_gate.ok)" ]; then echo "!! prayer gate not passed for current cal/ — run test/cal/prayer_gate.sh"; exit 1; fi
      python3 $N/test/v12/widget_gate.py || { echo "!! widget gate FAILED"; exit 1; }
      python3 $N/test/v12/battery_gate.py || { echo "!! battery gate FAILED"; exit 1; }
      python3 $N/test/v13/notif_ink_gate.py > /dev/null || { echo "!! notification ink gate FAILED (test/v13/notif_ink_gate.py)"; exit 1; }   # v13.1.7
      # every module jar must match the current sources (kc.sh source hash), so a stale feat.jar left by an old build cannot ship
      require_jars package
      # the overlap gate stamp (test/v10/gate.ok) records the md5 of the ui/feat/feat9 jars it passed on; compare content, not mtimes
      if [ -z "$SKIP_GATE" ]; then
        for m in ui feat feat9; do
          want=$(awk -v m=$m '$1==m{print $2}' $N/test/v10/gate.ok 2>/dev/null); have=$(md5sum < $B/jars/$m.jar | cut -d' ' -f1)
          [ -n "$want" ] && [ "$want" = "$have" ] || { echo "!! overlap/ellipsis gate has not passed for the current $m.jar — run test/v10/gate.sh (NJ_BUILD=$B)"; exit 1; }
        done
      fi
      [ -f $B/dexout/classes.dex ] && [ -z "$(find $B/jars -name '*.jar' -newer $B/dexout/classes.dex)" ] || { echo "!! dex output missing or older than the jars — run ./build.sh r8"; exit 1; }
      cp $B/base.apk $B/unaligned.apk
      (cd $B/dexout && zip -q -j $B/unaligned.apk classes*.dex)
      # v13.1.6 size: every compressed entry re-deflated with Zopfli (standard DEFLATE, readers unchanged; cached by content hash),
      # ne_geo.bin deflated too (it is read through Res.open, never openFd). Stored entries (arsc, audio, images, fonts) stay stored.
      if [ -z "$NJ_NO_ZOPFLI" ]; then python3 $N/tools/apk_zopfli.py $B/unaligned.apk $B/unaligned_z.apk $B/zcache && mv $B/unaligned_z.apk $B/unaligned.apk || { echo "!! Zopfli pass FAILED (pip install zopfli, or NJ_NO_ZOPFLI=1)"; exit 1; }; fi   # v13.1.7: fails loudly
      $ST/zipalign -f -p 4 $B/unaligned.apk $B/aligned.apk
      # review C1 (v12.2): no generated keys, no passwords in source. Passwords come from the environment
      # (NJ_KS_PASS / NJ_KEY_PASS), loaded from the untracked keys/signing.env if present. Missing keystore = hard failure,
      # because an APK signed with a fresh key cannot update the installed app.
      KS=${NJ_KEYSTORE:-$N/keys/nojum.jks}
      [ -f $N/keys/signing.env ] && . $N/keys/signing.env
      if [ ! -f "$KS" ]; then echo "!! keystore $KS missing — refusing to sign (see docs/SIGNING.md)"; exit 1; fi
      if [ -z "$NJ_KS_PASS" ] || [ -z "$NJ_KEY_PASS" ]; then echo "!! NJ_KS_PASS / NJ_KEY_PASS not set (keys/signing.env) — refusing to sign"; exit 1; fi
      export NJ_KS_PASS NJ_KEY_PASS
      java -jar $BT/lib/apksigner.jar sign --ks "$KS" --ks-pass env:NJ_KS_PASS --key-pass env:NJ_KEY_PASS --ks-key-alias ${NJ_KEY_ALIAS:-nojum} --v1-signing-enabled false --v2-signing-enabled true --v3-signing-enabled true --out $OUT/nojum.apk $B/aligned.apk
      java -jar $BT/lib/apksigner.jar verify --verbose $OUT/nojum.apk | head -6
      ls -la $OUT/nojum.apk ;;
*) echo "unknown stage $st"; exit 1 ;;
esac; done
