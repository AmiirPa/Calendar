#!/usr/bin/env python3
"""Official Iranian Hijri month starts for Solar Hijri year 1406, from the day-by-day pages of
«تقویم رسمی سال ۱۴۰۶ هجری شمسی» (نسخه نهایی), استخراج و تنظیم: شورای مرکز تقویم مؤسسهٔ ژئوفیزیک دانشگاه تهران.
  Source URL : https://calendar.ut.ac.ir/documents/2139738/7092644/Calendar-1406-Edited.pdf/5544e23e-f7e7-50f7-4cbf-48ece1c607a2?t=1794908705458
  Local copy : tools/cal/ut1406.pdf (sha256 07eb1f381fff44e340a885e25a46c96eb617827b920eda5dbb39f488fc6ad6a5; 18 pages,
               PDF created 2026-11-17; fetched via the Wayback capture of that exact URL, 2026-12-18, because calendar.ut.ac.ir
               answers 403 outside Iran)
Pages 4–15 hold one row per day (Farvardin … Esfand): weekday, Solar day, Hijri day + month + year, Gregorian day + month + year.
The script reads word boxes with `pdftotext -bbox-layout`, checks every row (Solar day sequence, Gregorian day = computed day,
Hijri day +1 or 1 after 29/30), derives each month start from the row where the Hijri day is 1, and writes
  iran_hijri_starts_1406.json (with the source citation), updates iran_hijri_table.json (flag 0 = official) and iran_tbl.kt.
Run from tools/cal:  python3 hijri_ut1406.py
"""
import re, json, datetime, subprocess, sys
PDF = 'ut1406.pdf'
URL = 'https://calendar.ut.ac.ir/documents/2139738/7092644/Calendar-1406-Edited.pdf/5544e23e-f7e7-50f7-4cbf-48ece1c607a2?t=1794908705458'
FA = '٠١٢٣٤٥٦٧٨٩۰۱۲۳۴۵۶۷۸۹'
def isnum(s): return bool(s) and all(c in FA or c.isdigit() for c in s)
def num(s): return int(''.join(str(FA.index(c) % 10) if c in FA else c for c in s))
def words(p):
    h = subprocess.run(['pdftotext', '-bbox-layout', '-f', str(p), '-l', str(p), PDF, '-'], capture_output=True, text=True).stdout
    return [(float(a), float(b), float(c), float(d), t.replace('&quot;', '"')) for a, b, c, d, t in
            re.findall(r'<word xMin="([\d.]+)" yMin="([\d.]+)" xMax="([\d.]+)" yMax="([\d.]+)">([^<]*)</word>', h)]
cx = lambda v: (v[0] + v[2]) / 2
WD = {'هﺒﻨش', 'هعمج'}   # "…شنبه" / "جمعه" as extracted (visual order)

rows = []
for p in range(4, 16):
    ws = words(p)
    first = sorted([w for w in ws if w[4] in WD and w[0] > 470], key=lambda w: w[1])[0]
    band = sorted([v for v in ws if abs(v[1] - first[1]) < 3 and v[0] < first[0] - 2 and isnum(v[4])], key=lambda v: -cx(v))
    small = [v for v in band if num(v[4]) < 1000]; big = [v for v in band if num(v[4]) >= 1000]
    cols = {'sday': cx(small[0]), 'hday': cx(small[1]), 'gday': cx(small[2]), 'hyear': cx(big[0]), 'gyear': cx(big[-1])}
    anchors = sorted(v[1] for v in ws if abs(cx(v) - cols['sday']) < 9 and isnum(v[4]) and v[1] > first[1] - 4)
    rec = {y: dict(page=p) for y in anchors}
    for name, x in cols.items():          # cells can sit up to ~9 pt off their row (multi-line occasions)
        for t in (v for v in ws if abs(cx(v) - x) < 9 and isnum(v[4]) and v[1] > first[1] - 4):
            y = min(anchors, key=lambda a: abs(a - t[1]))
            if abs(y - t[1]) <= 11:
                assert name not in rec[y], ('two values in one cell', p, name, t)
                rec[y][name] = num(t[4])
    for y in anchors:
        t = [v[4] for v in ws if cols['hyear'] + 8 < cx(v) < cols['hday'] - 6 and not isnum(v[4]) and v[4] != '"' and abs(v[1] - y) < 11]
        if t: rec[y]['hmon'] = ' '.join(t)
    rows += [rec[y] for y in anchors]

def g2j(d): return d.toordinal() + 1721425
start = datetime.date(2027, 3, 21)        # 1 Farvardin 1406 = 21 March 2027 (p.4, first row)
mlen = [31] * 6 + [30] * 5 + [29]         # 1406 is a common year
assert len(rows) == 365, len(rows)
days = []; i = 0
for m in range(12):
    for d in range(1, mlen[m] + 1):
        r = rows[i]; g = start + datetime.timedelta(days=i)
        assert r['page'] == 4 + m and r.get('sday') == d, ('solar', m + 1, d, r)
        assert r.get('gday') == g.day, ('gregorian', m + 1, d, g, r)
        days.append((m + 1, d, g, r['hday'], r.get('hmon', ''), r['page'])); i += 1
HM = ['محرم', 'صفر', 'ربیع‌الاول', 'ربیع‌الثانی', 'جمادی‌الاولی', 'جمادی‌الثانیه', 'رجب', 'شعبان', 'رمضان', 'شوال', 'ذی‌القعده', 'ذی‌الحجه']
PDF_HM = ['محرم', 'صفر', 'ربيع اﻻول', 'ربيع الثاني', 'جمادي اﻻولي', 'جمادي الثانيه', 'رجب', 'شعبان', 'رمضان', 'شوال', 'ذي القعده', 'ذي الحجه']
norm = lambda s: re.sub(r'[\sﻣ]', '', s.replace('ﻣ', 'م').replace('ﺑ', 'ب').replace('ﺒ', 'ب'))
y, m = 1448, 10                           # the year opens on 12 Shawwal 1448 (p.4)
assert days[0][3] == 12
starts = [dict(hijri='1448-10', jdn=g2j(days[0][2]) - 11, note='start implied by 1 Farvardin 1406 = 12 Shawwal 1448')]
prev = days[0][3]
for sm, sd, g, hd, hmon, page in days[1:]:
    if hd == prev + 1: prev = hd; continue
    assert hd == 1 and prev in (29, 30), ('hijri break', sm, sd, hd, prev)
    m += 1
    if m > 12: m, y = 1, y + 1
    name_pdf = norm(hmon[::-1])
    assert name_pdf == norm(PDF_HM[m - 1]), ('month name', y, m, hmon[::-1])
    starts.append(dict(hijri='%d-%02d' % (y, m), name=HM[m - 1], solar='1406-%02d-%02d' % (sm, sd), gregorian=g.isoformat(), jdn=g2j(g),
                       pdf_page=page, prev_month_length=prev))
    prev = hd
for a, b in zip(starts, starts[1:]):
    a['length'] = b['jdn'] - a['jdn']; assert a['length'] in (29, 30), a
starts[-1]['length'] = None
last = days[-1]
out = dict(source='تقویم رسمی سال ۱۴۰۶ هجری شمسی (نسخه نهایی) — استخراج و تنظیم: شورای مرکز تقویم مؤسسهٔ ژئوفیزیک دانشگاه تهران؛ منتشر ۲۰ آبان ۱۴۰۵',
           url=URL, local_copy='tools/cal/ut1406.pdf', sha256='07eb1f381fff44e340a885e25a46c96eb617827b920eda5dbb39f488fc6ad6a5',
           method='day-by-day pages 4–15 (365 rows) parsed by tools/cal/hijri_ut1406.py; every row checked',
           covers='1406-01-01 (12 Shawwal 1448) … 1406-12-29 (%d Shawwal 1449)' % last[3],
           starts=starts[1:], shawwal_1448=starts[0])
json.dump(out, open('iran_hijri_starts_1406.json', 'w'), ensure_ascii=False, indent=1)

# iran_hijri_table.json: [y, m, jdn, flag] flag 0 = official, 1 = predicted
tbl = json.load(open('iran_hijri_table.json'))
off = {tuple(map(int, s['hijri'].split('-'))): s['jdn'] for s in starts}
for r in tbl:
    k = (r[0], r[1])
    if k in off:
        if r[3] == 0: assert r[2] == off[k], ('official table disagrees with the 1406 PDF', k, r, off[k])
        r[2], r[3] = off[k], 0
open('iran_hijri_table.json', 'w').write('[' + ', '.join(json.dumps(r) for r in tbl) + ']')
seq = [r[2] for r in tbl if r[3] == 0]
first = next(r for r in tbl if r[3] == 0); lastr = [r for r in tbl if r[3] == 0][-1]
assert all(b - a in (29, 30) for a, b in zip(seq, seq[1:]))
open('iran_tbl.kt', 'w').write(
    '    private const val IR_FIRST_Y = %d\n    private const val IR_FIRST_M = %d\n' % (first[0], first[1]) +
    '    /** month starts (JDN) %d-%02d … %d-%02d: official Iranian calendars as published on time.ir (to 1448-10) and the official\n' % (first[0], first[1], lastr[0], lastr[1]) +
    '     *  1406 calendar of the Calendar Center, Institute of Geophysics, Univ. of Tehran (1448-11 … 1449-10; tools/cal/iran_hijri_starts_1406.json) */\n' +
    '    private val IR_STARTS = intArrayOf(' + ', '.join(map(str, seq)) + ')\n')
# the persian_holiday.db-derived vote files (hijri_extract.py / hijri_extract2.py) carried pre-publication values for these
# months; overwrite them with the official ones (re-running those extractors would bring the old values back — run this after them)
for fn, raw in (('iran_hijri_starts.json', False), ('iran_hijri_starts_raw.json', True)):
    d = json.load(open(fn))
    for s in starts:
        k = s['hijri']
        if raw: d[k] = [s['jdn']]
        else: d.setdefault(k, {'jyears': [1406]}); d[k]['jdn'] = s['jdn']; d[k]['src'] = 'official 1406 calendar, calendar.ut.ac.ir (iran_hijri_starts_1406.json)'
    if raw: json.dump(d, open(fn, 'w'))
    else: json.dump(d, open(fn, 'w'), indent=0)
for s in starts: print(s)
print('table official months:', len(seq), first[:2], '…', lastr[:2])
