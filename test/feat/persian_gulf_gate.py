#!/usr/bin/env python3
"""Gate (owner rule 2026-12-22): the false name for the Persian Gulf never appears in the app, in any language or file.
Scans assets/ (plain and .gz), res/ and src/ as UTF-8 bytes (also inside SQLite/bin files). Exit 1 on any hit."""
import gzip, os, re, sys
R = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
BAN = [s.encode("utf-8") for s in ("خلیج عربی", "خليج عربي", "الخليج العربي", "خلیج العربی", "الخلیج العربی")]
BAN_I = re.compile(rb"arabian\s+gulf", re.I)
hits = []
for top in ("assets", "res", "src"):
    for d, _, fs in os.walk(os.path.join(R, top)):
        for f in fs:
            p = os.path.join(d, f)
            try:
                b = open(p, "rb").read()
                if f.endswith(".gz"):
                    try: b = gzip.decompress(b)
                    except OSError: pass
            except OSError: continue
            if any(x in b for x in BAN) or BAN_I.search(b): hits.append(os.path.relpath(p, R))
print("persian_gulf_gate:", "FAIL " + ", ".join(hits) if hits else "OK (0 files)")
sys.exit(1 if hits else 0)
