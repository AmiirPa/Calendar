#!/usr/bin/env python3
"""v13.1.2 settings audit (static part): every preference key a settings row WRITES, the files that READ it, and keys with no reader.

Writers: kv.put("k", …), sw("k", …), ch("k", …), sel/seg helpers with a literal key, Settings property setters (Theme.kt Settings class).
Readers: kv.bool/int/str/float("k", …) and sp.getX("k", …) outside the writing row, plus Settings property getters used anywhere.
Output: TSV (key, writer files, reader files, verdict) to $NJ_SHOTS/settings_audit.tsv; exit 1 when a written key has no reader
(except keys listed in ALLOW with the reason).
"""
import os, re, sys, glob, collections
N = os.path.abspath(os.path.join(os.path.dirname(__file__), '..', '..'))
S = os.path.join(N, 'src/main/java/ir/nojum/calendar')
files = glob.glob(S + '/**/*.kt', recursive=True)
src = {f: open(f, encoding='utf-8').read() for f in files}
W = re.compile(r'(?:kv\.put|\bsw|\bch|\bswk|\bsel|\bseg|\bsl|\bslider|\btoggle)\(\s*"([a-zA-Z0-9_.]+)"')
R = re.compile(r'(?:\.bool|\.int|\.str|\.float|getBoolean|getInt|getString|getFloat|getLong|contains)\(\s*"([a-zA-Z0-9_.]+)"')
# Settings class properties: var name: T get() = kv.x("key", …)
props = dict(re.findall(r'var (\w+):[^\n]*?kv\.\w+\("([a-zA-Z0-9_.]+)"', src[os.path.join(S, 'gfx/ui/Theme.kt')]))
# v13.1.6: keys held in constants (const val KEY_LAYOUT = "home.layout") — kv.put(Home13.KEY_LAYOUT, …) / kv.int(KEY_INTENSITY, …)
consts = {}
for s in src.values():
    for n, k in re.findall(r'const val (\w+)\s*=\s*"([a-zA-Z0-9_.]+)"', s): consts[n] = k
CW = re.compile(r'(?:kv\.put|\bsw|\bch|\bswk|\bsel|\bseg)\(\s*(?:[\w.]+\.)?([A-Z][A-Z0-9_]+)\b')
CR = re.compile(r'(?:\.bool|\.int|\.str|\.float|getBoolean|getInt|getString|getFloat|getLong|contains)\(\s*(?:[\w.]+\.)?([A-Z][A-Z0-9_]+)\b')
writers = collections.defaultdict(set); readers = collections.defaultdict(set)
for f, s in src.items():
    rel = os.path.relpath(f, S)
    for k in W.findall(s): writers[k].add(rel)
    for k in R.findall(s): readers[k].add(rel)
    for n in CW.findall(s):
        if n in consts: writers[consts[n]].add(rel)
    for n in CR.findall(s):
        if n in consts: readers[consts[n]].add(rel)
    for p, k in props.items():
        if re.search(r'\.' + p + r'\b(?!\s*=[^=])', s): readers[k].add(rel)
# dynamic-key families read through a prefix (per-type notification settings, per-widget overrides, per-prayer flags …)
PREFIX_READ = ['n8.p.', 'notif.t.', 'nt.', 'w9.', 'adhan.', 'astro.n.', 'kw.', 'occx.', 'home13.', 'aod.', 'occ.cat.', 'pr.']
ALLOW = {   # written on purpose, read by nothing in the app: not user settings
    'migrate.offered': 'first-run marker (Launch) kept for diagnostics/backups; no row depends on it',
    'simple.offered': 'first-run marker (Launch) kept for diagnostics/backups; no row depends on it',
    'n8.wxIsDay': 'cached weather datum stored beside n8.wxcode for the notification; not a setting',
}
rows = []; bad = []
for k in sorted(writers):
    rd = readers.get(k, set())
    pref = any(k.startswith(p) for p in PREFIX_READ)
    verdict = 'read' if rd else ('prefix-read' if pref else 'NO READER')
    if verdict == 'NO READER' and k not in ALLOW: bad.append(k)
    rows.append((k, ','.join(sorted(writers[k])), ','.join(sorted(rd)), verdict))
out = os.environ.get('NJ_SHOTS', '/workspace/work/Calendar_shots'); os.makedirs(out, exist_ok=True)
with open(os.path.join(out, 'settings_audit.tsv'), 'w', encoding='utf-8') as fo:
    fo.write('key\twriters\treaders\tverdict\n')
    for r in rows: fo.write('\t'.join(r) + '\n')
print(f'settings audit: {len(rows)} written keys, {len(bad)} without a reader → {out}/settings_audit.tsv')
for k in bad: print('  NO READER', k, '←', ','.join(sorted(writers[k])))
sys.exit(1 if bad else 0)
