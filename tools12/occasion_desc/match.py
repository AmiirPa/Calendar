#!/usr/bin/env python3
"""Step 2b: pick articles per occasion from candidates.json (+ events.json wiki links + overrides.tsv) -> matches.json, review.tsv
 Per site (wp = fa.wikipedia, ws = fa.wikishia) up to 3 articles, each with role:
   occasion = article about the day/festival/event itself; subject = article about the person/thing the day is named after.
 Confidence: link (events.json wiki), exact (normalized title == a title part/entity), subset (all title tokens inside the occasion
 title, top-3 search hit), manual (overrides.tsv). Anything weaker is NOT used."""
import json, re, os, sys, urllib.parse
HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
from enumerate import norm
from concepts import OCC
HM = ['محرم', 'صفر', 'ربیع‌الاول', 'ربیع‌الثانی', 'جمادی‌الاول', 'جمادی‌الثانی', 'رجب', 'شعبان', 'رمضان', 'شوال', 'ذی‌القعده', 'ذی‌الحجه']
FA = str.maketrans('0123456789', '۰۱۲۳۴۵۶۷۸۹')

STOP = {'و', 'در', 'به', 'از', 'با', 'روز', 'روزه', 'جهانی', 'ملی', 'بین‌المللی', 'بین', 'المللی', 'حضرت', 'امام', 'سالروز', 'بزرگداشت', 'هفته', 'هفتهٔ',
        'ولادت', 'میلاد', 'شهادت', 'وفات', 'درگذشت', 'رحلت', 'جشن', 'آغاز', 'سال', 'عید', 'سعید', 'شب', 'زادروز', 'زاد', 'برای', 'علیه', 'های', 'ها',
        'یا', 'آیت‌الله', 'آیت', 'الله', 'حاج', 'سید', 'شیخ', 'مظلومانهٔ', 'تولد', 'ارتحال', 'دوران', 'دهه', 'دههٔ'}

def ntitle(t):
    t = norm(t).replace('ٔ', '').replace('\u200c', ' ').replace('أ', 'ا').replace('إ', 'ا').replace('آ', 'ا')
    t = re.sub(r'\((?:ع|س|ص|عج|ره|ق)\)', '', t)
    t = re.sub(r'\s*\([^)]*\)\s*$', '', t)
    t = re.sub(r'[«»"\'،,:]', ' ', t)
    return re.sub(r'\s+', ' ', t).strip()

def toks(t):
    return {w for w in ntitle(t).split() if w not in STOP and len(w) > 1}

def load_overrides():
    ov = {}
    p = HERE + '/overrides.tsv'
    if not os.path.exists(p): return ov
    for line in open(p, encoding='utf-8'):
        if not line.strip() or line.startswith('#'): continue
        f = line.rstrip('\n').split('\t')
        # oid  site  action(set|add|none)  titles separated by |   [role]
        oid, site, act = f[0], f[1], f[2]
        titles = [x for x in (f[3].split('|') if len(f) > 3 and f[3] else [])]
        role = f[4] if len(f) > 4 and f[4] else None
        ov.setdefault(oid, []).append((site, act, titles, role))
    return ov

def role_of(title, o):
    nt = ntitle(title)
    if re.search(r'^(روز|جشن|عید|شب|هفته|واقعه|نبرد|جنگ|عملیات|قیام|نهضت|انقلاب|کودتا|فاجعه|زیارت|مراسم|ماه)\b', nt) or nt in ntitle(o['clean']) and len(toks(nt)) >= 2 and not re.search(r'^(امام|حضرت)', nt):
        return 'occasion'
    return 'subject'

def main():
    C = json.load(open(HERE + '/candidates.json', encoding='utf-8'))
    ov = load_overrides()
    out = []
    for o in C:
        qs = o['queries']
        qn = {ntitle(q) for q in qs} | {ntitle('روز ' + q) for q in qs}
        qtok = toks(o['clean'])
        pick = {'wp': [], 'ws': []}
        if o.get('wiki'):
            t = urllib.parse.unquote(o['wiki'].split('/wiki/', 1)[1]).replace('_', ' ')
            pick['wp'].append(dict(title=t, conf='link', role=role_of(t, o)))
        for s in ('wp', 'ws'):
            seen = {ntitle(p['title']) for p in pick[s]}
            for q in qs:
                for rank, h in enumerate(o['cand'][s].get(q, [])):
                    for t in (h['title'], h.get('redirect')):
                        if not t: continue
                        n = ntitle(t)
                        conf = None
                        if n in qn: conf = 'exact'
                        elif rank < 3 and toks(t) and toks(t) <= qtok and (len(toks(t)) >= 2 or len(qtok) <= 2): conf = 'subset'
                        if conf and ntitle(h['title']) not in seen:
                            pick[s].append(dict(title=h['title'], conf=conf, role=role_of(h['title'], o)))
                            seen.add(ntitle(h['title']))
                        if conf: break
            pick[s] = sorted(pick[s], key=lambda p: ({'manual': 0, 'curated': 0, 'link': 1, 'exact': 2, 'subset': 3}[p['conf']], p['role'] != 'occasion'))[:3]
        if o['type'] == 'religious' or o['calendar'] == 'hijri':
            cur = {'wp': [], 'ws': []}
            for rx, wp, ws, role in OCC:
                if re.search(rx, o['title']):
                    for s, ts in (('wp', wp), ('ws', ws)):
                        for t in ts:
                            if all(ntitle(p['title']) != ntitle(t) for p in cur[s]):
                                cur[s].append(dict(title=t, conf='curated', role=role))
            for s in ('wp', 'ws'):
                keep = [p for p in pick[s] if p['conf'] in ('link', 'exact') and p['role'] == 'occasion'
                        and all(ntitle(p['title']) != ntitle(c['title']) for c in cur[s])]
                if not cur[s]:
                    keep = [p for p in pick[s] if p['conf'] in ('link', 'exact')]
                pick[s] = sorted(cur[s], key=lambda p: p['role'] != 'occasion') + keep
            if o['calendar'] == 'hijri' and o['rule'] == 'fixed' and o['day']:
                pick['ws'].append(dict(title=('%d %s' % (o['day'], HM[o['month'] - 1])).translate(FA), conf='curated', role='day'))
        for site, act, titles, role in ov.get(o['oid'], []):
            sites = ('wp', 'ws') if site == '*' else (site,)
            for s in sites:
                if act in ('set', 'none'): pick[s] = []
                for t in titles:
                    if all(ntitle(p['title']) != ntitle(t) for p in pick[s]):
                        pick[s].append(dict(title=t, conf='manual', role=role or role_of(t, o)))
                if act == 'drop':
                    pick[s] = [p for p in pick[s] if ntitle(p['title']) not in {ntitle(x) for x in titles}]
        o2 = {k: v for k, v in o.items() if k != 'cand'}
        o2['pick'] = pick
        o2['top'] = {s: [h['title'] for q in qs for h in o['cand'][s].get(q, [])[:3]] for s in ('wp', 'ws')}
        out.append(o2)
    json.dump(out, open(HERE + '/matches.json', 'w', encoding='utf-8'), ensure_ascii=False, indent=0)
    with open(HERE + '/review.tsv', 'w', encoding='utf-8') as f:
        for o in out:
            f.write('\t'.join([o['oid'], o['type'] or '', o['title'],
                               ' | '.join('%s[%s/%s]' % (p['title'], p['conf'][0], p['role'][0]) for p in o['pick']['wp']) or '-',
                               ' | '.join('%s[%s/%s]' % (p['title'], p['conf'][0], p['role'][0]) for p in o['pick']['ws']) or '-']) + '\n')
    n = len(out)
    print('occasions', n, 'with wp', sum(1 for o in out if o['pick']['wp']), 'with ws', sum(1 for o in out if o['pick']['ws']),
          'none', sum(1 for o in out if not o['pick']['wp'] and not o['pick']['ws']))

if __name__ == '__main__':
    main()
