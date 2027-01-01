#!/bin/bash
# 13.2.2: notification day/night, colour scheme and repetition gate — see DayNightGate.kt (JVM) + the static checks below.
# Needs the core…ui jars (compile_check or build.sh). Exit 0 = PASS.
T=${NJ_TOOLS:-/workspace/work/tools}; export JAVA_HOME=$T/jdk-17.0.21+9 PATH=$T/jdk-17.0.21+9/bin:$PATH
N=${NJ_ROOT:-$(cd "$(dirname "$0")/../.." && pwd)}; J=${NJ_BUILD:-$N/build}/jars; STD=$T/kotlinc/kotlinc/lib/kotlin-stdlib.jar; O=${TMPDIR:-/tmp}/daynightgate; rm -rf $O; mkdir -p $O
CP=$(for k in core astro cal places ikh conv data gl ui; do printf "%s:" $J/$k.jar; done)
$T/kotlinc/kotlinc/bin/kotlinc -jvm-target 17 -nowarn -cp $CP -d $O $N/test/F/AwtG2.kt $N/test/notif/DayNightGate.kt 2>&1 | grep -E "error" -A2
[ -f $O/ir/nojum/calendar/test/notif/DayNightGate.class ] || { echo "!! gate did not compile"; exit 1; }
java -Dnj.assets=$N/assets -Djava.awt.headless=true -cp $O:$CP:$STD ir.nojum.calendar.test.notif.DayNightGate || exit 1
python3 - "$N" <<'PY' || exit 1
import re, sys, os, glob
N = sys.argv[1]; A = f'{N}/src/main/java/ir/nojum/calendar/app'; U = f'{N}/src/main/java/ir/nojum/calendar/gfx/ui'
fail = []
def rd(p): return open(p, encoding='utf-8').read()
# 1. one system-mode source; no colour from the app theme in notification code
for f in ['Notify.kt', 'Notif13A.kt', 'NText.kt', 'NFont.kt', 'StatusItems.kt', 'Alerts.kt', 'V6Android.kt', 'Extras.kt']:
    s = rd(f'{A}/{f}')
    if 'Resources.getSystem().configuration.uiMode' in s: fail.append(f'{f}: reads the night mode itself (use SysNight.isNight)')
for f in ['Notif13A.kt', 'NText.kt', 'NFont.kt', 'StatusItems.kt']:
    s = rd(f'{A}/{f}')
    for bad in ['Theme.accent', 'Theme.TEXT', 'Theme.isLight', 'Theme.light', 'WStyle.themed', 'Theme.CLEAN_INDIGO', '0xFFEDEBF5', '0xFF1C1B22', '0xFF5A5866', '0xFFB9B6C6']:
        if bad in s: fail.append(f'{f}: notification colour from {bad}')
for f in ['Notif13.kt', 'Simple.kt', 'NotifTypes.kt']:
    s = rd(f'{U}/{f}')
    seg = s
    if f == 'Simple.kt': seg = s[s.index('fun paintNotif'):]
    if f == 'Notif13.kt': seg = s[s.index('fun pal('):s.index('// ---- #106')]
    if f == 'NotifTypes.kt': seg = s[s.index('fun paint('):s.index('/** Sample message')]
    if 'NotifInk' not in seg: fail.append(f'{f}: notification colours not from NotifInk')
    for bad in ['Theme.accent', 'Theme.isLight', 'Theme.light']:
        if bad in seg and f != 'Simple.kt': fail.append(f'{f}: {bad} in the notification painter')
s = rd(f'{A}/NotifNight.kt')
for need in ['UiModeManager', 'setIcon(id, "setImageIcon"', 'setColorInt(', 'fun changed(', 'fun mark(']:
    if need not in s: fail.append(f'NotifNight.kt: missing {need}')
# 2. every picture body is rendered per mode (SysNight.render + apply), no single setImageViewBitmap of a text picture
for f, n in [('Notif13A.kt', 2), ('NText.kt', 2), ('NFont.kt', 2)]:
    s = rd(f'{A}/{f}')
    if s.count('SysNight.render(') < n: fail.append(f'{f}: picture not rendered per system mode')
    if re.search(r'setImageViewBitmap\((R\.id\.n14_img|id\(ctx, "n14_img"\)|iid)', s): fail.append(f'{f}: single-mode picture (setImageViewBitmap on n14_img)')
if 'SysNight.render(' not in rd(f'{A}/Notify.kt'): fail.append('Notify.kt: direct-boot picture not per mode')
# 3. re-post triggers
nj = rd(f'{A}/NjApp.kt'); dc = rd(f'{A}/DayChange.kt'); ny = rd(f'{A}/Notify.kt'); al = rd(f'{A}/Alerts.kt'); ma = rd(f'{A}/MainActivity.kt')
if not re.search(r'override fun onConfigurationChanged[\s\S]{0,300}SysNight\.changed', nj): fail.append('NjApp: no onConfigurationChanged → re-render')
if 'ACTION_CONFIGURATION_CHANGED' not in dc: fail.append('DayChange: no runtime ACTION_CONFIGURATION_CHANGED receiver')
if not re.search(r'SysNight\.changed\(ctx\)\) \{ NjApp\.warmUpBlocking\(ctx\); Notifier\.refreshAll\(ctx, "uimode"\)', dc): fail.append('DayChange.onProcessStart: no mode check')
if '"uimode"' not in ny.split('FORCE_WHY')[1][:80]: fail.append('Notify: "uimode" not a forced re-post reason')
if 'SysNight.changed(ctx)' not in ny or 'Alerts.repostLive(ctx)' not in ny or 'SysNight.mark(ctx)' not in ny: fail.append('Notify.refreshAll: no mode check / alert re-post / mark')
if ny.count('SysNight.changed(ctx)') < 3: fail.append('Notify: refreshHourOnly/refreshAfterAlert do not check the mode')
if 'fun repostLive(' not in al or 'remember(ctx, id, m, channel, key)' not in al: fail.append('Alerts: live alerts are not re-posted')
if 'refreshAsync(applicationContext, "uimode")' not in ma: fail.append('MainActivity: mode switch does not use «uimode»')
for f, pat in [('Notif13A.kt', 'SysNight.token(ctx)'), ('Notify.kt', 'SysNight.token(ctx)'), ('StatusItems.kt', 'SysNight.token(ctx)')]:
    if pat not in rd(f'{A}/{f}'): fail.append(f'{f}: signature without the render token')
# 4. resources: values / values-night pairs, contrast on the reference shades, layouts use them
def colors(p):
    if not os.path.exists(p): return {}
    return dict(re.findall(r'<color name="(nj_n_[a-z_]+)">([^<]+)</color>', rd(p)))
L = colors(f'{N}/res/values/colors.xml'); D = colors(f'{N}/res/values-night/colors.xml')
keys = ['nj_n_primary', 'nj_n_primary_container', 'nj_n_on_primary_container', 'nj_n_on_surface', 'nj_n_on_surface_variant', 'nj_n_error']
for k in keys:
    if k not in L or k not in D: fail.append(f'colour {k} missing in values or values-night')
def rgb(h): h = h.lstrip('#'); h = h[-6:]; return tuple(int(h[i:i+2], 16) for i in (0, 2, 4))
def lum(c):
    def l(v): v /= 255; return v / 12.92 if v <= 0.03928 else ((v + .055) / 1.055) ** 2.4
    return .2126 * l(c[0]) + .7152 * l(c[1]) + .0722 * l(c[2])
def cr(a, b): x, y = lum(a), lum(b); return (max(x, y) + .05) / (min(x, y) + .05)
LB = ['#FFFFFF', '#FAF9FD', '#F7F6FB', '#F2F2F2', '#EEEEF3', '#E6E6EB']; DB = ['#000000', '#121212', '#1B1B1F', '#1E1E24', '#252529', '#2A2A30', '#303036', '#3A3A40']
for k, need in [('nj_n_on_surface', 7), ('nj_n_on_surface_variant', 4.5), ('nj_n_primary', 4.5), ('nj_n_error', 4.5)]:
    for name, M, B in [('light', L, LB), ('dark', D, DB)]:
        if k in M:
            w = min(cr(rgb(M[k]), rgb(b)) for b in B)
            if w < need: fail.append(f'{k} ({name}) {M[k]}: {w:.2f}:1 < {need}')
# the pill: system notification text (light ≈ #1F1F1F, dark ≈ #E3E3E3 / white) and onPrimaryContainer on the container tone
for name, M, inks in [('light', L, ['#1F1F1F', '#000000', '#212121']), ('dark', D, ['#E3E3E3', '#FFFFFF', '#E6E1E5'])]:
    if 'nj_n_primary_container' in M:
        for ink in inks + [M.get('nj_n_on_primary_container', '#000000')]:
            w = cr(rgb(ink), rgb(M['nj_n_primary_container']))
            if w < 4.5: fail.append(f'pill ({name}) {ink} on {M["nj_n_primary_container"]}: {w:.2f}:1')
for q in ['values-v31', 'values-night-v31']:
    C = colors(f'{N}/res/{q}/colors.xml')
    for k in ['nj_n_primary', 'nj_n_primary_container']:
        if k not in C: fail.append(f'{q}: {k} missing (Android 12+ dynamic tones)')
pill = rd(f'{N}/res/drawable/n_pill.xml')
if '@color/nj_n_primary_container' not in pill: fail.append('n_pill.xml: not the primaryContainer resource')
for p in sorted(glob.glob(f'{N}/res/layout/n13_alert_f*.xml')):
    x = rd(p)
    if 'android:id="@+id/a_stripe"' in x and '@color/nj_n_primary' not in x: fail.append(f'{os.path.basename(p)}: stripe not @color/nj_n_primary')
    if re.search(r'#[0-9A-Fa-f]{8}"/>\s*\n<ImageView android:id="@\+id/a_glyph"', x): fail.append(f'{os.path.basename(p)}: fixed stripe colour')
    for m in re.finditer(r'<(TextView|Chronometer)\b[^>]*>', x):
        if 'android:textColor=' in m.group(0): fail.append(f'{os.path.basename(p)}: hard-coded text colour')
# 5. repetition rules in the posting code (the JVM part checks the wording)
if 'به افق ${s.placeName}") }   // 13.2.2' not in al: fail.append('Alerts: direct-boot adhan body still repeats the title')
if re.search(r'"\$\{p\.titleFa\}: \$\{fmt\(', al): fail.append('Alerts: an adhan body repeats «prayer: time»')
if 'ترتیب کلدانی' in al or 'محاسبه‌ی ساعات نابرابر' in al: fail.append('Alerts: constant method text in the hourly alert')
nt = rd(f'{A}/NText.kt')
if 'NotifTypes.collapsedTitle(' not in nt: fail.append('NText: collapsed title repeats the time')
if not re.search(r'else if \(tgt != null && \(nextI < 0', ny): fail.append('Notify: «بعدی» line repeats the highlighted prayer cell')
# 6. occasions (13.2.2): never cut / first-only / glued to the sun line
for f, bad in [(f'{A}/V3Android.kt', 'occ.take(42)'), (f'{A}/Extras.kt', 'it.title.take(28)'), (f'{U}/Widgets5.kt', 'mf(t.sunset)}" + (t.occasions'),
               (f'{U}/Notif13.kt', 'occasions.filter { it.kind != 3 }.take(3)'), (f'{U}/NotifTypes.kt', 'items.take(5)'), (f'{A}/Notify.kt', 'filter { it.kind != 3 }.take(3).forEach')]:
    if bad in rd(f): fail.append(f'{os.path.basename(f)}: occasions still cut / first-only ({bad})')
for f in ['Notif13.kt', 'WidgetsV9.kt', 'Widgets5.kt', 'Home13.kt']:
    if 'OccLines.' not in rd(f'{U}/{f}'): fail.append(f'{f}: occasions not laid out by OccLines')
for p in sorted(glob.glob(f'{N}/res/layout/n12_date_f*.xml')):
    x = rd(p)
    if 'android:id="@+id/s_occh"' not in x or '@color/nj_n_error' not in x or '@color/nj_n_on_surface_variant' not in x: fail.append(f'{os.path.basename(p)}: occasion rows missing / not resource-coloured')
    if re.search(r's_occ[^>]*maxLines', x): fail.append(f'{os.path.basename(p)}: occasion rows capped')
print('static:', 'PASS' if not fail else 'FAIL'); [print('  ' + f) for f in fail]
sys.exit(1 if fail else 0)
PY
echo "daynight gate: PASS"
