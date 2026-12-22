#!/usr/bin/env python3
"""#81 widget gate (static, offline — NOT a device render). Exit 0 = PASS.
For every APPWIDGET provider in the manifest: info xml + initialLayout exist. For every clock layout: a TextClock with an id,
visible, opaque text colour, non-empty 12/24 h formats, and the Kotlin builder sets an opaque theme colour on it. The digit
glyphs (Vazirmatn metrics) must land inside the TextClock box for every digital style at the default and a small widget size.
Boot: RestartReceiver handles BOOT_COMPLETED, LOCKED_BOOT_COMPLETED, MY_PACKAGE_REPLACED, TIME_SET, TIMEZONE_CHANGED,
(review 1-L1, v13.1.4: DATE_CHANGED is not delivered to manifest receivers on API 26+ = minSdk, so the live receiver in DayChange
registers it; OEM QUICKBOOT goes to the rate-limited QuickbootReceiver); the widget job (JobScheduler, persisted) is declared and scheduled after boot."""
import re, sys, os
N = __import__('os').environ.get('NJ_ROOT') or __import__('os').path.abspath(__import__('os').path.join(__import__('os').path.dirname(__file__), '../..')); fails = []; ok = 0  # v12.4: repo-relative (review N13)
man = open(f'{N}/android/AndroidManifest.xml').read()
def chk(c, msg):
    global ok
    if c: ok += 1
    else: fails.append(msg)
recv = re.findall(r'<receiver[^>]*android:name="([^"]+)"[^>]*>(.*?)</receiver>', man, re.S)
prov = [(n, b) for n, b in recv if 'APPWIDGET_UPDATE' in b]
chk(len(prov) >= 20, f'only {len(prov)} widget providers')
for n, b in prov:
    m = re.search(r'android:resource="@xml/([^"]+)"', b); chk(m is not None, f'{n}: no provider info')
    if not m: continue
    x = f'{N}/res/xml/{m.group(1)}.xml'; chk(os.path.exists(x), f'{n}: missing {x}')
    if not os.path.exists(x): continue
    il = re.search(r'initialLayout="@layout/([^"]+)"', open(x).read()); chk(il and os.path.exists(f'{N}/res/layout/{il.group(1)}.xml'), f'{n}: initialLayout')
kt = open(f'{N}/src/main/java/ir/nojum/calendar/app/Extras.kt').read()
for lay in ['widget_clock'] + [f'c12_digital_{i}' for i in range(2, 8)]:
    s = open(f'{N}/res/layout/{lay}.xml').read()
    for tc in re.findall(r'<TextClock(.*?)/>', s, re.S):
        i = re.search(r'android:id="@\+id/(\w+)"', tc); chk(i, f'{lay}: TextClock without id')
        if not i: continue
        tid = i.group(1)
        chk('visibility="gone"' not in tc and 'visibility="invisible"' not in tc, f'{lay}/{tid}: hidden')
        col = re.search(r'textColor="#([0-9A-Fa-f]{8})"', tc); chk(col and col.group(1)[:2].upper() == 'FF', f'{lay}/{tid}: textColor not opaque')
        chk(re.search(r'format24Hour="[^"]+"', tc) and re.search(r'format12Hour="[^"]+"', tc), f'{lay}/{tid}: format missing')
        chk(re.search(rf'setTextColor\(R\.id\.{tid},', kt) or (tid in ('c_hh', 'c_mm') and 'rv.setTextColor(id, c)' in kt), f'{lay}/{tid}: builder does not set the theme colour')
        chk(re.search(rf'R\.id\.{tid}, "setFormat24Hour"', kt) or (tid in ('c_hh', 'c_mm') and '"setFormat24Hour", f)' in kt), f'{lay}/{tid}: builder does not set the format')
chk(kt.count('or 0xFF000000.toInt()') >= 3, 'theme colours not forced opaque')
# digit placement with Vazirmatn metrics (hhea ascent 2100, descent 1100, digit height ~1400 of 2048) — same formula as WClock12.timeSize
w12 = open(f'{N}/src/main/java/ir/nojum/calendar/gfx/ui/WClock12.kt').read()
k = float(re.search(r'fun timeSize\(bw: Float, bh: Float, chars: Int\): Float = min\(bh \* \.(\d+)f', w12).group(1)) / 100
top = dict(re.findall(r'(\d) -> \.(\d+)f', re.search(r'fun timeTop.*', w12).group(0))); bot = dict(re.findall(r'(\d) -> \.(\d+)f', re.search(r'fun timeBot.*', w12).group(0)))
for (W, H) in [(300, 170), (180, 110), (250, 250)]:
    for st in range(2, 8):
        bh = H * (float('.' + bot[str(st)]) - float('.' + top[str(st)])); chars = 2 if st == 7 else 5
        if st == 7: bh /= 2
        sz = max(10.0, min(bh * k, (W - 16) * .94 / (chars * .56)))
        asc, desc, dig = sz * 2100 / 2048, sz * 1100 / 2048, sz * 1400 / 2048
        base = asc if asc + desc > bh else (bh - asc - desc) / 2 + asc
        chk(base - dig >= -0.5 and base <= bh + 0.5, f'style {st} @ {W}x{H}: digits outside the box (base {base:.1f}, box {bh:.1f})')
# boot / time receivers and persisted widget job
rr = re.search(r'android:name="\.app\.RestartReceiver".*?</receiver>', man, re.S).group(0)
for a in ['BOOT_COMPLETED', 'LOCKED_BOOT_COMPLETED', 'MY_PACKAGE_REPLACED', 'TIME_SET', 'TIMEZONE_CHANGED']:
    chk(f'android.intent.action.{a}"' in rr, f'RestartReceiver lacks {a}')
dc = open(os.path.join(N, 'src/main/java/ir/nojum/calendar/app/DayChange.kt'), encoding='utf-8').read()
chk('addAction(Intent.ACTION_DATE_CHANGED)' in dc, 'live receiver lacks DATE_CHANGED')
qb = re.search(r'android:name="\.app\.QuickbootReceiver".*?</receiver>', man, re.S)
chk(qb is not None and 'QUICKBOOT_POWERON' in qb.group(0), 'QuickbootReceiver missing')
chk('RECEIVE_BOOT_COMPLETED' in man, 'no RECEIVE_BOOT_COMPLETED permission')
chk(re.search(r'NjJob"[^>]*BIND_JOB_SERVICE|BIND_JOB_SERVICE[^>]*NjJob"', man) is not None, 'NjJob not declared with BIND_JOB_SERVICE')
jobs = open(f'{N}/src/main/java/ir/nojum/calendar/app/Jobs.kt').read(); dc = open(f'{N}/src/main/java/ir/nojum/calendar/app/DayChange.kt').read()
chk('WG_NOW' in jobs and 'setPersisted(true)' in jobs and 'Jobs.widgetsNow(ctx)' in dc, 'widget boot job missing')
print(f'WIDGET GATE: checks={ok} failures={len(fails)}'); [print('  FAIL', f) for f in fails]
sys.exit(1 if fails else 0)
