#!/bin/bash
# 13.2.3: daily notification + occasion presentation gate — see DailyGate.kt. Needs the jars (compile_check or build.sh). Exit 0 = PASS.
T=${NJ_TOOLS:-/workspace/work/tools}; export JAVA_HOME=$T/jdk-17.0.21+9 PATH=$T/jdk-17.0.21+9/bin:$PATH
N=$(cd "$(dirname "$0")/../.." && pwd); export NJ_ROOT=$N; J=${NJ_BUILD:-$N/build}/jars; STD=$T/kotlinc/kotlinc/lib/kotlin-stdlib.jar; O=${TMPDIR:-/tmp}/dailygate; rm -rf $O; mkdir -p $O
CP=$(for k in core astro cal places ikh conv data gl ui feat feat9; do printf "%s:" $J/$k.jar; done)
$T/kotlinc/kotlinc/bin/kotlinc -jvm-target 17 -nowarn -cp $CP -d $O $N/test/F/AwtG2.kt $N/test/notif/DailyGate.kt 2>&1 | grep -E "error" -A2
[ -f $O/ir/nojum/calendar/test/notif/DailyGate.class ] || { echo "!! gate did not compile"; exit 1; }
java -Dnj.assets=$N/assets -Djava.awt.headless=true -cp $O:$CP:$STD ir.nojum.calendar.test.notif.DailyGate || exit 1
python3 - "$N" <<'PY' || exit 1
import sys, re, glob
N = sys.argv[1]; fail = []
# the standard layout carries the big day number; occasions are on-surface (not the faint variant)
for f in glob.glob(f'{N}/res/layout/n12_date_f*.xml'):
    s = open(f, encoding='utf-8').read()
    if 'id="@+id/s_day"' not in s: fail.append(f'{f}: no s_day view')
    if re.search(r's_occ"[^>]*nj_n_on_surface_variant', s): fail.append(f'{f}: occasions in the faint variant colour')
s = open(f'{N}/src/main/java/ir/nojum/calendar/app/Notify.kt', encoding='utf-8').read()
if 'listOf("تعطیل")' in s: fail.append('Notify.kt: «تعطیل» prepended to the dates line')
if 'StdNotif.compose(' not in s: fail.append('Notify.kt: standard notification text not from StdNotif')
# no bare "نیمه‌شب" label for the prayer-time midnight in the UI lists
for f in glob.glob(f'{N}/src/main/java/ir/nojum/calendar/gfx/ui/**/*.kt', recursive=True):
    t = open(f, encoding='utf-8').read()
    for m in re.finditer(r'"نیمه‌شب"', t): fail.append(f'{f}: bare «نیمه‌شب» label')
for x in fail: print('FAIL', x)
sys.exit(1 if fail else 0)
PY
echo "DAILY STATIC OK"
