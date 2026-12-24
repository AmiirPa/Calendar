#!/usr/bin/env python3
import os as _os; NJ_ROOT = _os.environ.get('NJ_ROOT') or _os.path.abspath(_os.path.join(_os.path.dirname(_os.path.abspath(__file__)), '../..'))
"""#96 static settings-wiring audit: every literal pref key written with kv.put("k", …) must also be read somewhere
(kv.bool/int/str/float/long("k" …) or a prefix read). Exit 1 when a written key has no reader. Source scan only."""
import re, glob, sys
S = NJ_ROOT + '/src/main/java/ir/nojum/calendar'
txt = {p: open(p).read() for p in glob.glob(S + '/**/*.kt', recursive=True)}
allt = '\n'.join(txt.values())
w = set(re.findall(r'\.put\("([A-Za-z0-9_.]+)"', allt))
r = set(re.findall(r'\.(?:bool|int|str|float|long|has)\("([A-Za-z0-9_.]+)"', allt))
dyn = set(re.findall(r'\.(?:bool|int|str|float|long)\("([A-Za-z0-9_.]+)\$', allt))   # prefix reads like "n8.p.${…}"
dead = sorted(k for k in w if k not in r and not any(k.startswith(p) for p in dyn))
print(f'SETTINGS WIRING: written={len(w)} read={len(r)} dead={len(dead)}')
for k in dead: print('  DEAD', k)
sys.exit(1 if dead else 0)
