#!/bin/bash
# v13.1.6 settings gate: (1) static audit — every key a settings row writes has a reader (settings_audit.py);
# (2) runtime — each display setting, incl. the 13.1.6 modes (AMOLED, home layouts, hero animation level, widget transparency,
#     seasonal effects, motion master), changes observable state at once through app.liveApply() (SettingsEffect.kt).
T=${NJ_TOOLS:-/workspace/work/tools}; export JAVA_HOME=$T/jdk-17.0.21+9 PATH=$T/jdk-17.0.21+9/bin:$PATH
N=$(cd "$(dirname "$0")/../.." && pwd); J=${NJ_BUILD:-$N/build}/jars; STD=$T/kotlinc/kotlinc/lib/kotlin-stdlib.jar; O=/tmp/settingsgate; rm -rf $O; mkdir -p $O; fail=0
python3 $N/test/v13/settings_audit.py || fail=1
CP=$J/core.jar:$J/astro.jar:$J/cal.jar:$J/places.jar:$J/ikh.jar:$J/conv.jar:$J/data.jar:$J/gl.jar:$J/ui.jar:$J/feat.jar:$J/feat9.jar
$T/kotlinc/kotlinc/bin/kotlinc -jvm-target 17 -nowarn -cp $CP -d $O $N/test/v13/SettingsEffect.kt 2>&1 | grep -E "error" -A2
java -Djava.awt.headless=true -cp $O:$CP:$STD:$T/sqlite-jdbc.jar ir.nojum.calendar.test.v13.SettingsEffect || fail=1
# (3) v13.1.6: EVERY written key (old and new) must change what the app renders / does (SettingsAll: surfaces + probes); only the
#     three write-only markers are exempt. Per-key results: $NJ_SHOTS/settings_runtime.tsv
SH=${NJ_SHOTS:-/workspace/work/Calendar_shots}; mkdir -p $O/all
$T/kotlinc/kotlinc/bin/kotlinc -jvm-target 17 -nowarn -cp $CP -d $O/all $N/test/F/AwtG2.kt $N/test/v12/SqlJvm.kt $N/test/v13/SettingsAll.kt 2>&1 | grep -E "error" -A2
python3 $N/test/v13/settings_keys.py $O/keys.tsv
java -Djava.awt.headless=true -cp $O/all:$CP:$STD:$T/sqlite-jdbc.jar ir.nojum.calendar.test.v13.SettingsAll $O/keys.tsv $SH | tee $O/all.txt | grep -v "^trace\|^keys"
grep -q "no-effect=0, unreached=0" $O/all.txt || fail=1
[ $fail = 0 ] && echo "SETTINGS GATE PASS" || { echo "SETTINGS GATE FAIL"; exit 1; }
