import os as _os; NJ_ROOT = _os.environ.get('NJ_ROOT') or _os.path.abspath(_os.path.join(_os.path.dirname(_os.path.abspath(__file__)), '../..'))
"""assets/feat/world_holidays_fa.tsv : raw name index -> Persian name + short Persian explanation (offline translate toggle).
Base translations: tools/occ/fa_[1-4].tsv (written for Nojum v11; explanation lines are short factual notes)."""
import re, glob
from norm import names, base
T = {}
for f in sorted(glob.glob('fa_*.tsv')):
    for l in open(f, encoding='utf-8'):
        p = l.rstrip('\n').split('\t')
        if len(p) == 3: T[p[0]] = (p[1], p[2])
def one(raw):
    s = raw.strip(); tags = []
    if re.search(r'\((observed|substitute day|in lieu|observed, estimated)\)', s, re.I) or re.search(r'substitut', s, re.I): tags.append('comp')
    if re.search(r'estimated', s, re.I): tags.append('est')
    m = re.match(r'^(Day off|Bridge holiday|Holiday|Alternative holiday|Substitute holiday|Substituted holiday)(?: \([^)]*\))? (for|after|of) ', s, re.I)
    pre = (m.group(1).lower(), m.group(2).lower()) if m else None
    b = base(s)
    fa, ds = T[b]
    if pre:
        if pre[1] == 'after': fa = 'روز پس از ' + fa
        elif pre[0].startswith('bridge'): fa = 'تعطیلی میانی ' + fa; tags.append('bridge')
        else: fa = 'تعطیلی جبرانی ' + fa; tags.append('comp')
    return fa, ds, tags
out = []; miss = 0
for i in sorted(names):
    raw = names[i]
    parts = [p.strip() for p in raw.split(';')] if ';' in raw else [raw]
    fas = []; dss = []; tags = set()
    for p in parts:
        try: fa, ds, tg = one(p)
        except KeyError: miss += 1; fa, ds, tg = '', '', []
        fas.append(fa); dss.append(ds); tags |= set(tg)
    fa = '؛ '.join(x for x in fas if x)
    if 'comp' in tags and not fa.startswith('تعطیلی جبرانی'): fa += ' (جبرانی)'
    if 'est' in tags: fa += ' (تاریخ تخمینی)'
    ds = ' '.join(dict.fromkeys(x for x in dss if x))
    if 'comp' in tags: ds += ' روز جبرانی، چون مناسبت با تعطیل هفتگی یکی شده است.'
    if 'est' in tags: ds += ' تاریخ قمری پیش‌بینی است و ممکن است با رؤیت هلال یک روز جابه‌جا شود.'
    out.append('%d\t%s\t%s' % (i, fa, ds.strip()))
# per-country overrides for generic names («National Day» means a different event in every country)
inv = {}
for i in names: inv.setdefault(names[i], i)
cco = []
for l in open('fa_cc.tsv', encoding='utf-8'):
    p = l.rstrip('\n').split('\t')
    if len(p) != 4: continue
    if p[1] not in inv: print('cc override: unknown name', p); continue
    cco.append('%s:%d\t%s\t%s' % (p[0], inv[p[1]], p[2], p[3]))
out += cco
hdr = ('# Persian names + short explanations for assets/feat/world_holidays.txt (#N index). Nojum v11, written offline from public\n'
       '# knowledge; %d unique base names cover all %d raw names. Format: index\\tPersian name\\texplanation\n' % (len(T), len(names)))
open(NJ_ROOT + '/assets/feat/world_holidays_fa.tsv', 'w', encoding='utf-8').write(hdr + '\n'.join(out) + '\n')
print('raw', len(names), 'base', len(T), 'missing', miss)
