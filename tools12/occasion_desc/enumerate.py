#!/usr/bin/env python3
import os as _os; NJ_ROOT = _os.environ.get('NJ_ROOT') or _os.path.abspath(_os.path.join(_os.path.dirname(_os.path.abspath(__file__)), '../..'))
"""Step 1: enumerate every occasion the app shows -> occasions.json
 Sources: assets/cal/events.json (id = event id) and assets/cal/shia_occ.tsv (WS rows only; OFF rows duplicate events.json hijri
 events and are linked to their event id). shia_occ ids: 's<month>_<day>_<sha1(title)[:6]>' (stable while the title is unchanged)."""
import json, re, hashlib, os
N = NJ_ROOT
HERE = os.path.dirname(os.path.abspath(__file__))

def norm(s):
    s = s.replace('ي', 'ی').replace('ك', 'ک').replace('ى', 'ی').replace('ة', 'ه').replace('ۀ', 'هٔ')
    s = s.replace('\u200d', '').replace('\u200f', '').replace('\u200e', '')
    return re.sub(r'[ \t]+', ' ', s).strip()

def clean(t):
    t = norm(t)
    t = re.sub(r'\((?:ع|س|ص|عج|ره|قدس سره|رض|ق)\)', '', t)
    t = re.sub(r'\([^)]*(?:[\d۰-۹]|ه\.ش|ه‍\.ش|ق|م|ش)\s*\)', '', t)   # (۱۳۵۷ ه‍.ش) etc
    t = re.sub(r'\((?:آخرین|اولین|نخستین|دومین)[^)]*\)', '', t)
    t = re.sub(r'(?:در )?سال\s*[\d۰-۹]+\s*(?:ق|ه\.ق|قمری|خورشیدی|ه\.ش|ش|م)?\.?', '', t)
    t = re.sub(r'[\d۰-۹]+\s*(?:ق|ه\.ق|قمری)\.?(?=\s|$|/)', '', t)
    t = re.sub(r'در\s+[\d۰-۹]+\s+عام\s*‌?الفیل\.?', '', t)
    t = re.sub(r'\s+', ' ', t).strip(' .،-–/')
    return t

PREFIX = r'^(?:سالروز|روز ملی|روز جهانی|روز بین‌المللی|روز بزرگداشت|بزرگداشت|روز|هفتهٔ|هفته|زادروز|زاد روز|ولادت|میلاد|شهادت|وفات|درگذشت|رحلت|ارتحال|جشن|آغاز|عید سعید|عید|شب)\s+'
def entity(t):
    e = t
    for _ in range(3):
        e2 = re.sub(PREFIX, '', e)
        e2 = re.sub(r'^(?:حضرت|امام زاده|مظلومانهٔ|مظلومانه|سعید)\s+', lambda m: '' if m.group(0).strip() in ('حضرت', 'مظلومانهٔ', 'مظلومانه', 'سعید') else m.group(0), e2)
        if e2 == e: break
        e = e2
    return e.strip()

out = []
ev = json.load(open(N + '/assets/cal/events.json', encoding='utf-8'))
for e in ev['events']:
    c = clean(e['title'])
    out.append(dict(oid=str(e['id']), event_id=e['id'], src='events.json', calendar=e['calendar'], type=e.get('type'),
                    month=e.get('month', 0), day=e.get('day', 0), rule=e.get('rule'), holiday=e.get('holiday', False),
                    tags=e.get('tags', []), title=e['title'], clean=c, entity=entity(c),
                    wiki=e.get('wiki')))
for line in open(N + '/assets/cal/shia_occ.tsv', encoding='utf-8'):
    if not line.strip() or line.startswith('#'): continue
    p = line.rstrip('\n').split('\t')
    if len(p) < 8 or p[7] != 'WS': continue
    m, d, title = int(p[0]), int(p[1]), p[4]
    oid = 's%d_%d_%s' % (m, d, hashlib.sha1(title.encode()).hexdigest()[:6])
    c = clean(title)
    out.append(dict(oid=oid, event_id=None, src='shia_occ.tsv', calendar='hijri', type='religious', month=m, day=d, rule='fixed',
                    holiday=p[3] == '1', tags=[], title=title, clean=c, entity=entity(c), wiki=None, note=p[5]))
json.dump(out, open(HERE + '/occasions.json', 'w', encoding='utf-8'), ensure_ascii=False, indent=0)
print('occasions', len(out), 'events.json', sum(1 for o in out if o['src'] == 'events.json'), 'shia_occ WS', sum(1 for o in out if o['src'] != 'events.json'))
