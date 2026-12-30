import os as _os
NJ_ROOT = _os.environ.get('NJ_ROOT') or _os.path.abspath(_os.path.join(_os.path.dirname(_os.path.abspath(__file__)), '../..'))
"""Assemble assets/astro/scorpio_table.bin from $NJ_SC_DIR/sc_*.tsv (default tools/astro/out/) (output of GenScorpio = MoonInScorpio.intervalsExact).
Format (see ScorpioTable in MoonInScorpio.kt): b"NJSC", i32 version=1, i64 coverFrom, i64 coverTo, then per mode (0 SIGN, 1 CONSTELLATION)
i32 n + n x (i64 start, i64 end), little-endian, sorted by start."""
import glob, struct, datetime, os, sys
OUT = NJ_ROOT + '/assets/astro/scorpio_table.bin'
ms = lambda y: int(datetime.datetime(y, 1, 1, tzinfo=datetime.timezone.utc).timestamp() * 1000)
SC_DIR = os.environ.get('NJ_SC_DIR') or NJ_ROOT + '/tools/astro/out'   # dir holding GenScorpio's sc_<year>.tsv chunks
files = sorted(glob.glob(SC_DIR + '/sc_*.tsv'))
years = sorted(int(os.path.basename(f)[3:7]) for f in files)
# coverage must be contiguous: chunks are [y, y+20) except the last [2121, 2123)
exp = list(range(1921, 2122, 20))
if years != exp: sys.exit('missing chunks: %s' % sorted(set(exp) - set(years)))
iv = {0: {}, 1: {}}
for f in files:
    for l in open(f):
        m, a, b = l.split('\t'); iv[int(m)][int(a)] = int(b)
frm, to = ms(1921), ms(2123)
with open(OUT, 'wb') as w:
    w.write(b'NJSC' + struct.pack('<iqq', 1, frm, to))
    for m in (0, 1):
        L = sorted(iv[m].items())
        # sanity: strictly increasing, non-overlapping
        for (a, b), (c, d) in zip(L, L[1:]): assert a < b <= c, (m, a, b, c)
        w.write(struct.pack('<i', len(L)))
        for a, b in L: w.write(struct.pack('<qq', a, b))
print(OUT, os.path.getsize(OUT), 'SIGN', len(iv[0]), 'CONSTELLATION', len(iv[1]))
