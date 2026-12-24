import os as _os; NJ_ROOT = _os.environ.get('NJ_ROOT') or _os.path.abspath(_os.path.join(_os.path.dirname(_os.path.abspath(__file__)), '../..'))
import re, collections, json
L = open(NJ_ROOT + '/assets/feat/world_holidays.txt', encoding='utf-8').read().split('\n')
names = {}
for l in L:
    if l.startswith('#N'):
        i, n = l[2:].split('\t', 1); names[int(i)] = n
PRE = r'^(Day off|Bridge holiday|Holiday|Alternative holiday|Substitute holiday|Substituted holiday|Day off \(substituted from [^)]*\)) (for|after|of) '
def base(n):
    s = n.strip()
    s = re.sub(r'\s*\((substitute day|observed|estimated|observed, estimated|in lieu)\)', '', s, flags=re.I)
    s = re.sub(PRE, '', s, flags=re.I)
    s = re.sub(r'\s*\((observed|estimated|observed, estimated|in lieu|substitute|substituted|from [^)]*|[^)]*substituted[^)]*)\)', '', s, flags=re.I)
    s = re.sub(r'^(Day off|Bridge holiday|Holiday) (for|after) ', '', s, flags=re.I)
    s = re.sub(r'\s*\((observed|estimated)[^)]*\)', '', s, flags=re.I)
    return s.strip(' ;')
# which countries / dates
occ = collections.defaultdict(lambda: dict(cc=set(), dates=collections.Counter(), years=set()))
cc = None
for l in L:
    if l.startswith('@'): cc = l[1:].split('\t')[0]; continue
    if not l or l.startswith('#'): continue
    y, rest = l.split('\t', 1)
    for it in rest.split(','):
        if ':' not in it: continue
        md, ix = it.split(':')
        for k in ix.split('+') if '+' in ix else [ix]:
            try: b = base(names[int(k)])
            except Exception: continue
            for part in [b] if ';' not in b else [p.strip() for p in b.split(';')]:
                o = occ[part]; o['cc'].add(cc); o['dates'][md] += 1; o['years'].add(y)
print(len(names), len(occ))
json.dump({k: dict(cc=sorted(v['cc']), dates=dict(v['dates']), nyears=len(v['years'])) for k, v in occ.items()}, open('occ.json', 'w'), ensure_ascii=False, indent=0)
open('names.txt', 'w').write('\n'.join(sorted(occ)))
