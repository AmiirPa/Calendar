#!/usr/bin/env python3
import os as _os; NJ_ROOT = _os.environ.get('NJ_ROOT') or _os.path.abspath(_os.path.join(_os.path.dirname(_os.path.abspath(__file__)), '../..'))
"""#105 static half of openperf_gate. FAILS on 12.0.15 sources. Checks:
 1 per-frame allocations in draw paths (UiHostView.onDraw, BackdropView.render/schedule, AndroidG2 text/glowText/tashkeel/textBlock/
   shadow 9-slice): no `.fontMetrics` getter (allocates), no Rect()/RectF()/Paint(/floatArrayOf/intArrayOf/Path() per call,
   and the cached StaticLayout key must not contain the live `$alpha` (→ a new StaticLayout for every text block on every fade frame)
 2 Typeface.create/createFromAsset/createFromFile never in open paths (App.openFeature/buildPage/rebuildFeature, UiHostView.onDraw,
   MainActivity.onResume/tick) nor anywhere in the pure UI unit gfx/ui (feature pages)
 3 SharedPreferences commit() on the main thread: only the uncaught-exception handler may use commit()
 4 the render-thread background must stop while a tool page is open (BackdropView.schedule returns on currentFeature != null),
   particles capped (no undelayed postFrameCallback), lite = static
 5 the «گزارش کندی» recorder is wired (Perf.install/onResume/onPause, settings action perfReport)
"""
import re, sys, os, glob
R = sys.argv[1] if len(sys.argv) > 1 and sys.argv[1] else NJ_ROOT + '/src/main/java/ir/nojum/calendar'
fails = []; checks = 0
def rd(p):
    p = os.path.join(R, p); return open(p, encoding='utf-8').read() if os.path.exists(p) else ''
def fn_body(src, name):
    m = re.search(r'\n(\s*)(?:override |private |internal )*fun ' + re.escape(name) + r'\b', src)
    if not m: return ''
    ind = len(m.group(1).replace('\n', '')); rest = src[m.end():]
    nx = re.search(r'\n {0,%d}(?:override |private |internal |@\w+ )*(?:fun|val|var|class|object|init)\b' % ind, rest)
    return src[m.start(): m.end() + (nx.start() if nx else len(rest))]
def chk(cond, msg):
    global checks; checks += 1
    if not cond: fails.append(msg)
ALLOC = re.compile(r'\.fontMetrics\b|[^\w.](?:Rect|RectF|Path)\(\)|[^\w.]Paint\(|floatArrayOf\(|intArrayOf\(')
g2 = rd('app/AndroidG2.kt'); uh = rd('app/UiHostView.kt'); bd = rd('app/BackdropView.kt'); ma = rd('app/MainActivity.kt'); app = rd('gfx/ui/App.kt')
for src, f, nm in [(uh, 'onDraw', 'UiHostView'), (bd, 'render', 'BackdropView'), (bd, 'schedule', 'BackdropView'),
                   (g2, 'text', 'AndroidG2'), (g2, 'glowText', 'AndroidG2'), (g2, 'tp', 'AndroidG2')]:
    b = fn_body(src, f); chk(b != '', f'{nm}.{f} not found')
    for ln in b.splitlines():
        if ALLOC.search(ln) and 'getOrPut' not in ln: fails.append(f'1 per-frame allocation in {nm}.{f}: {ln.strip()[:110]}')
# shadow 9-slice (the drawBitmap loop over src/dst)
m = re.search(r'\n.*val us = .*\n.*\n\s*for \(i in 0\.\.2\)', g2); chk(m is not None, 'shadow 9-slice not found')
if m and ALLOC.search(m.group(0)): fails.append('1 per-frame allocation in AndroidG2 shadow 9-slice (Rect()/RectF()/arrays)')
for k in re.findall(r'val key = "[^\n]*', g2):
    chk('|$alpha' not in k, f'1 StaticLayout cache key contains live $alpha (rebuild every fade frame): {k[:80]}')
# 2 typeface creation in open paths
TF = re.compile(r'Typeface\.(?:create|createFromAsset|createFromFile)\b|FontManager\.load\(')
for src, f, nm in [(app, 'openFeature', 'App'), (app, 'buildPage', 'App'), (app, 'rebuildFeature', 'App'), (uh, 'onDraw', 'UiHostView'), (ma, 'onResume', 'MainActivity')]:
    b = fn_body(src, f); chk(not TF.search(b), f'2 Typeface/font load on main in open path {nm}.{f}')
tick = re.search(r'private val tick = object : Runnable \{.*?\n    \} \}', ma, re.S); chk(tick is not None and not TF.search(tick.group(0)), '2 Typeface in MainActivity ticker')
for p in glob.glob(os.path.join(R, 'gfx/ui/**/*.kt'), recursive=True):
    s = open(p, encoding='utf-8').read(); checks += 1
    if TF.search(s): fails.append(f'2 Typeface creation in UI unit {os.path.relpath(p, R)}')
# 3 commit() on main
for p in glob.glob(os.path.join(R, '**/*.kt'), recursive=True):
    for i, ln in enumerate(open(p, encoding='utf-8'), 1):
        if re.search(r'\.edit\(\).*\.commit\(\)|\bcommit\(\)', ln) and 'beginTransaction' not in ln:
            checks += 1
            if 'last.crash' in ln: continue   # uncaught-exception handler: process is dying, apply() would be lost
            fails.append(f'3 SharedPreferences commit() (blocks the caller on disk): {os.path.relpath(p, R)}:{i}')
# 4 background animation vs tool page
sc = fn_body(bd, 'schedule')
chk(re.search(r'currentFeature != null[^\n]*return', sc) is not None, '4 BackdropView keeps animating while a tool page is open (no currentFeature check in schedule)')
chk(re.search(r'Ui\.lite[^\n]*return', sc) is not None, '4 lite mode does not render the background static')
chk(re.search(r'postFrameCallback\(cb\)', sc) is None, '4 particles scheduled every vsync (uncapped; ≤ 30 fps required)')
# 5 recorder wired
pf = rd('app/Perf.kt'); chk('setMessageLogging' in pf and 'addOnFrameMetricsAvailableListener' in pf, '5 Perf watchdog/frame metrics missing')
chk('Perf.install(' in ma and 'Perf.onResume(' in ma and 'Perf.onPause(' in ma and '"perfReport"' in ma, '5 Perf not wired in MainActivity')
chk('action("perfReport")' in rd('gfx/ui/Screens.kt'), '5 settings entry «گزارش کندی» missing')
# 6 v12.0.17 #105b: GlassCard cache key must not carry touch/gen counters; a tap re-rasterises a card at most once (dirty -> cver++ once)
wd = rd('gfx/ui/Widgets.kt')
for k in re.findall(r'g\.cached\("gc[^\n]*', wd):
    checks += 1
    if re.search(r'touchGen|lastGen|cacheGen|\$\{?[A-Za-z.]*[Gg]en\b', k): fails.append(f'6 GlassCard cache key contains a touch/gen counter: {k[:90]}')
chk('touchGen' not in wd, '6 touchGen still present in Widgets.kt')
chk(re.search(r'if \(dirty\) \{ cver\+\+; dirty = false \}', wd) is not None and '>= 250L' in wd, '6 GlassCard re-cache not limited to once per dirty period after 250 ms stable')
for f in fails: print('FAIL', f)
print(f'perf_static: {checks} checks, {len(fails)} failures'); sys.exit(1 if fails else 0)
