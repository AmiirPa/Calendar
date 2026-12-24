#!/bin/bash
# v13.1.5 «no default city» gate (owner: «شهر پیش‌فرض نباشد؛ تهران هیچ‌جا نباشد؛ بعد از اولین اجرا خودم انتخاب می‌کنم»).
# (1) static: no hard-coded default coordinates / city in src/ (Settings defaults, PlaceStore, scenes, launch), the adhan / alarm
#     planner and the alarm handler are gated on a chosen city;  (2) JVM: NoCityTest (fresh install has no place, nothing
#     location-based computed or rendered on Home / pages / widgets / notification previews, every page opens, choosing a city works).
# Usage: NJ_BUILD=/tmp/b_x test/v13/nocity_gate.sh   (needs the jars of `./build.sh mods data gl ui feat feat9`)
. "$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/../../nj_env.sh"   # NJ_ROOT + NJ_TOOLS, relative defaults
N=$NJ_ROOT; T=$NJ_TOOLS; export JAVA_HOME=$T/jdk-17.0.21+9 PATH=$T/jdk-17.0.21+9/bin:$PATH
J=${NJ_BUILD:-$N/build}/jars; STD=$T/kotlinc/kotlinc/lib/kotlin-stdlib.jar; O=${TMPDIR:-/tmp}/nocitygate; rm -rf "$O"; mkdir -p "$O"
python3 - "$N" <<'PY' || exit 1
import re, sys, os
N = sys.argv[1]; S = os.path.join(N, 'src/main/java/ir/nojum/calendar')
bad = []
# Tehran's coordinates (any precision) and the Tehran name used as a value outside lists of reference cities / world clocks
coord = re.compile(r'35\.6[89]\d*f?\s*,\s*51\.(3[89]|4[0-2])\d*f?')
# lines that may name Tehran's position: reference-city lists (crescent sighting sites of the official Iranian calendar, world
# clocks, sky-visibility comparison cities, the sa'd/nahs reference table) — data, never a default for the user
ALLOW = {'cal/Hijri.kt': 'crescent reference sites of the official Iranian calendar',
         'gfx/ui/feat/PClock.kt': 'world-clock city list', 'gfx/ui/feat9/P121Sky.kt': 'crescent-visibility comparison cities',
         'gfx/ui/feat/PV3Time.kt': 'night-length comparison cities', 'astro/saad/SaadCalendar.kt': 'reference table cities (doc + list)'}
for root, _, files in os.walk(S):
    for f in files:
        if not f.endswith('.kt'): continue
        p = os.path.join(root, f); rel = os.path.relpath(p, S); src = open(p, encoding='utf-8').read()
        for i, l in enumerate(src.split('\n'), 1):
            if coord.search(l) and rel not in ALLOW: bad.append(f'{rel}:{i}: Tehran coordinates: {l.strip()[:120]}')
            # any default for the place keys must be empty / NaN
            for m in re.finditer(r'kv\.(float|str)\("place\.(lat|lon|name|tz|cc)",\s*([^)]*)\)', l):
                v = m.group(3).strip()
                if v not in ('Float.NaN', '""', 'Double.NaN'): bad.append(f'{rel}:{i}: default for place.{m.group(2)} = {v}')
            if re.search(r'(placeName|userName|name)\s*(=|\?:)\s*"تهران"', l): bad.append(f'{rel}:{i}: Tehran as a default name')
            if re.search(r'kv\.put\("place\.(tz|name|lat|lon)",\s*"?(Asia/Tehran|تهران|35\.)', l): bad.append(f'{rel}:{i}: writes a default place')
            if re.search(r'@Volatile var (userLat|userLon|lat|lon)\s*=\s*[0-9]', l): bad.append(f'{rel}:{i}: numeric default position')
# the planner and the alarm handler wait for a chosen city
a = open(os.path.join(S, 'app/Alerts.kt'), encoding='utf-8').read()
for need in ['if (s.prayerAlerts && city)', '"prayer" -> if (!late && s.hasPlace', '"prayer_pre" -> if (!late && s.hasPlace', 'city && NotifTypes.on(s.kv, "ayat")']:
    if need not in a: bad.append(f'app/Alerts.kt: missing gate «{need}»')
th = open(os.path.join(S, 'gfx/ui/Theme.kt'), encoding='utf-8').read()
if 'kv.str("place.name", "")' not in th or 'kv.float("place.lat", Float.NaN)' not in th: bad.append('Theme.kt: Settings place defaults are not empty/NaN')
print('static: ' + ('clean' if not bad else 'FAIL'))
for b in bad: print('  ' + b)
sys.exit(1 if bad else 0)
PY
CP=$J/core.jar:$J/astro.jar:$J/cal.jar:$J/places.jar:$J/ikh.jar:$J/conv.jar:$J/data.jar:$J/gl.jar:$J/ui.jar:$J/feat.jar:$J/feat9.jar
"$T/kotlinc/kotlinc/bin/kotlinc" -jvm-target 17 -nowarn -cp "$CP" -d "$O" "$N/test/F/AwtG2.kt" "$N/test/v12/SqlJvm.kt" "$N/test/v13/NoCityTest.kt" 2>&1 | grep -E "error" -A2
# the parts run in separate JVMs (the page sweep in chunks of $CHUNK) so each fits a short time limit; PART=base|pages|city runs one
run() { NJ_ROOT=$N java -Djava.awt.headless=true "$@" -cp "$O:$CP:$STD:$T/sqlite-jdbc.jar" ir.nojum.calendar.test.v13.NoCityTest || { echo "nocity gate: FAIL ($*)"; exit 1; }; }
CHUNK=${CHUNK:-40}; NP=${NPAGES:-400}
[ -z "$PART" -o "$PART" = base ] && run -Dpart=base
if [ -z "$PART" -o "$PART" = pages ]; then
  for ((i=${FROM:-0}; i<${TO:-$NP}; i+=CHUNK)); do out=$(run -Dpart=pages -Dfrom=$i -Dto=$((i+CHUNK))) || { echo "$out"; exit 1; }; echo "$out" | grep -vE '^ok '
    echo "$out" | grep -qE "pages $i\.\.([0-9]+) of \1\b" && break; done
fi
[ -z "$PART" -o "$PART" = city ] && run -Dpart=city
echo "nocity gate: PASS"
