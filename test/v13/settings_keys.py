#!/usr/bin/env python3
"""v13.1.6: every written settings key with its type, default and candidate values → keys.tsv (input of SettingsAll.kt)."""
import os, re, glob, csv, sys, collections
N = os.path.abspath(os.path.join(os.path.dirname(__file__), '..', '..')); S = N + '/src/main/java/ir/nojum/calendar'
src = {f: open(f, encoding='utf-8').read() for f in glob.glob(S + '/**/*.kt', recursive=True)}
allsrc = '\n'.join(src.values())
consts = dict(re.findall(r'const val (\w+)\s*=\s*"([a-zA-Z0-9_.]+)"', allsrc))
audit = os.environ.get('NJ_SHOTS', '/workspace/work/Calendar_shots') + '/settings_audit.tsv'
keys = [r[0] for r in list(csv.reader(open(audit, encoding='utf-8'), delimiter='\t'))[1:]]
def names(k): return ['"%s"' % k] + [r'(?:[\w.]+\.)?' + n for n, v in consts.items() if v == k]
out = []
for k in keys:
    typ = None; deff = None; cands = []
    for nm in names(k):
        for m in re.finditer(r'\.(bool|int|str|float)\(\s*' + nm + r'\s*,\s*([^)]*?)\)', allsrc):
            typ = typ or m.group(1); deff = deff if deff is not None else m.group(2).strip()
        for m in re.finditer(r'(?:kv\.put|\bsw|\bch|\bswk|\bsel|\bseg)\(\s*' + nm + r'\s*,\s*("[^"]*"|-?[\d.]+f?|true|false)', allsrc): cands.append(m.group(1))
        for m in re.finditer(r'\.str\(\s*' + nm + r'[^)]*\)\s*(?:==|!=)\s*("[^"]*")', allsrc): cands.append(m.group(1))
    if typ is None:   # written only (put) — infer from the written literal
        c = cands[0] if cands else ''
        typ = 'bool' if c in ('true', 'false') else 'str' if c.startswith('"') else 'float' if c.endswith('f') or '.' in c else 'int' if c else 'unknown'
    out.append((k, typ, deff or '', '|'.join(dict.fromkeys(cands))))
with open(sys.argv[1], 'w', encoding='utf-8') as f:
    for r in out: f.write('\t'.join(r) + '\n')
print(len(out), 'keys', collections.Counter(r[1] for r in out))
