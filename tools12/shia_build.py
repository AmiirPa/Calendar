#!/usr/bin/env python3
import os as _os; NJ_ROOT = _os.environ.get('NJ_ROOT') or _os.path.abspath(_os.path.join(_os.path.dirname(_os.path.abspath(__file__)), '..'))
"""v12.0.5: assets/cal/shia_occ.tsv — every Shia-calendar entry with its source.
 Sources:
  OFF  assets/cal/events.json hijri events (official calendar 1405: time.ir / calendar.ut.ac.ir)
  WS   WikiShia «فهرست مناسبت‌های شیعه», revision 1421807 (last edited 2025-10-11), saved as docs/sources/wikishia_shia_occasions.html
 WikiShia rows that duplicate an official entry on the same day are dropped (the official wording wins).
 Excluded on purpose (not occasions of the Iranian/Shia calendar but deaths of caliphs/rulers listed by WikiShia as events):
  رخداد/شادی rows about the deaths of Yazid, Abu Bakr, Umar and the killing of Uthman — listed in docs/shia_occ_excluded.tsv.
 Columns: month, day (0 = last day of month), kind (0 eid/joy 1 birth 2 martyrdom/mourning 3 devotional 4 historic), off (1 official holiday), title, note, src
"""
import json, re, html
N = NJ_ROOT
WS_URL = 'https://fa.wikishia.net/view/فهرست_مناسبت‌های_شیعه (نسخه‌ی ۱۴۲۱۸۰۷)'
FA_D = str.maketrans('۰۱۲۳۴۵۶۷۸۹', '0123456789')
SYN = [('زین العابدین', 'سجاد'), ('زین‌العابدین', 'سجاد'), ('علی النقی', 'هادی'), ('محمد تقی', 'جواد'), ('محمّد تقی', 'جواد'), ('قائم', 'مهدی'),
       ('امام زمان', 'مهدی'), ('مبعث', 'بعثت'), ('عاشورای', 'عاشورا'), ('تاسوعای', 'تاسوعا'), ('رسول اکرم', 'پیامبر'), ('موسی کاظم', 'کاظم'),
       ('جعفر صادق', 'صادق'), ('محمد باقر', 'باقر'), ('رحلت', 'درگذشت'), ('ابوطالب', 'ابوطالب'), ('فاطمهٔ', 'فاطمه')]
def toks(s):
    for a, b in SYN: s = s.replace(a, b)
    s = re.sub(r'\((ع|س|ص|عج|ره|ق)\)', ' ', s); s = re.sub(r'[\d۰-۹]+', ' ', s)
    s = s.replace('\u200c', ' ').replace('ي', 'ی').replace('ك', 'ک')
    stop = {'سال', 'به', 'و', 'از', 'در', 'روز', 'حضرت', 'امام', 'روایتی', 'ه.ق', 'ق', 'قمری', 'ه‍.ق', 'با', 'تا', 'شهادت', 'ولادت', 'وفات', 'درگذشت', 'سعید', 'ماه'}
    return {w for w in re.findall(r'[\u0600-\u06FF]{2,}', s) if w not in stop}
def kindOf(t, typ):
    if re.search(r'شب قدر|ایام[‌ ]?البیض|عرفه|دحو|اعتکاف|لیلة', t): return 3
    if typ == 'عزا' or re.search(r'شهادت|وفات|درگذشت|رحلت|ارتحال|ضربت|تخریب', t): return 2
    if re.search(r'ولادت|میلاد|تولد', t): return 1
    if typ == 'شادی' or re.search(r'عید|مبعث|ازدواج|غدیر', t): return 0
    return 4
out = []
# official
ev = json.load(open(N + '/assets/cal/events.json', encoding='utf-8'))
srcName = {'time.ir': 'تقویم رسمی ۱۴۰۵ (time.ir)', 'calendar.ut.ac.ir': 'تقویم رسمی ۱۴۰۵ مرکز تقویم مؤسسه‌ی ژئوفیزیک دانشگاه تهران'}
seen = set()
for e in ev['events']:
    if e['calendar'] != 'hijri' or not re.search(r'امام|حضرت|عید|شب قدر|عاشورا|تاسوعا|اربعین|مبعث|غدیر|عرفه|رسول|ایام|هجرت|مباهله|قبله|صحیفه|نهج', e['title']) or re.search(r'خمینی|آل سعود', e['title']): continue
    if e.get('rule') not in ('fixed', 'end_of_month'): continue
    d = 0 if e['rule'] == 'end_of_month' else e['day']
    key = (e['month'], d, e['title'])
    if key in seen: continue
    seen.add(key)
    out.append(dict(m=e['month'], d=d, kind=kindOf(e['title'], ''), off=1 if e.get('holiday') else 0, title=e['title'], note='',
                    src=' · '.join(srcName.get(s, s) for s in e.get('src', [])), origin='OFF'))
# WikiShia
s = open(N + '/docs/sources/wikishia_shia_occasions.html', encoding='utf-8').read()
t = re.search(r'<table border="1".*?</table>', s, re.S).group(0)
def clean(x):
    x = re.sub(r'<sup.*?</sup>', '', x, flags=re.S); x = re.sub(r'<[^>]+>', '', x); return re.sub(r'\s+', ' ', html.unescape(x)).strip()
month = 0; day = None; excluded = []
for r in re.findall(r'<tr.*?</tr>', t, re.S)[1:]:
    c = [clean(x) for x in re.findall(r'<t[dh][^>]*>(.*?)</t[dh]>', r, re.S)]
    if len(c) == 1: month += 1; day = None; continue
    if c[0] in ('عزا', 'شادی', 'رخداد'): typ, title, note = c[0], c[1], (c[2] if len(c) > 2 else '')
    else:
        dd = c[0].translate(FA_D)
        if dd == 'آخر': day = [0]
        elif re.fullmatch(r'\d+', dd): day = [int(dd)]
        else: day = [int(x) for x in re.findall(r'\d+', dd)][:1]   # «۱۳و۱۴و۱۵» → starts on 13
        typ, title, note = c[1], c[2], (c[3] if len(c) > 3 else '')
    if re.search(r'یزید بن معاویه|ابوبکر|عمر بن خطاب|قتل عثمان', title): excluded.append((month, day[0], typ, title)); continue
    for d in day:
        dup = [o for o in out if o['origin'] == 'OFF' and o['m'] == month and o['d'] == d and len(toks(o['title']) & toks(title)) >= 1]
        if dup: continue
        out.append(dict(m=month, d=d, kind=kindOf(title, typ), off=0, title=title, note=note, src='ویکی‌شیعه، فهرست مناسبت‌های شیعه', origin='WS'))
assert month == 12, month
out.sort(key=lambda o: (o['m'], o['d'] if o['d'] else 31, o['origin'] != 'OFF'))
with open(N + '/assets/cal/shia_occ.tsv', 'w', encoding='utf-8') as f:
    f.write('# Nojum Shia calendar v12.0.5. OFF = official calendar 1405 (time.ir, calendar.ut.ac.ir); WS = ' + WS_URL + '\n')
    for o in out: f.write('\t'.join(str(o[k]).replace('\t', ' ') for k in ('m', 'd', 'kind', 'off', 'title', 'note', 'src', 'origin')) + '\n')
with open(N + '/docs/shia_occ_excluded.tsv', 'w', encoding='utf-8') as f:
    f.write('month\tday\twikishia_type\ttitle\treason\n')
    for x in excluded: f.write('%d\t%d\t%s\t%s\tdeath of a caliph/ruler listed as an event, not an occasion of the Iranian/Shia calendar\n' % x)
print('entries', len(out), 'OFF', sum(o['origin'] == 'OFF' for o in out), 'WS', sum(o['origin'] == 'WS' for o in out), 'excluded', len(excluded))
