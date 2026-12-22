#!/usr/bin/env python3
"""v13.1.4 data clean-up (owner report «تکراری»): drops rows of assets/v121/occ_extra.tsv.gz that repeat another row of the same day
(same calendar, month, day), the same year and the same semantic key (tools/occ/occnorm.py). The row kept is the first one, except
that a row from a non-«رسمی» category with a description wins over a bare one. Idempotent; prints what it dropped.
Rows of different years (e.g. the same office filled in two years) are kept."""
import gzip, os, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__))); from occnorm import key
R = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__)))); P = f"{R}/assets/v121/occ_extra.tsv.gz"
lines = gzip.open(P, "rt", encoding="utf-8").read().split("\n")
first = {}; drop = set()
for i, l in enumerate(lines):
    p = l.split("\t")
    if l.startswith("#") or len(p) < 9 or not p[1].isdigit(): continue
    k = (p[1], p[3], p[4], p[2], key(p[8].split("\n")[0]))
    if k not in first: first[k] = i; continue
    j = first[k]; q = lines[j].split("\t")
    better = len(p) > 9 and p[9].strip() and not (len(q) > 9 and q[9].strip())
    if better: drop.add(j); first[k] = i
    else: drop.add(i)
for i in sorted(drop): print("drop", lines[i].split("\t")[0], lines[i].split("\t")[8][:70])
if drop:
    out = "\n".join(l for i, l in enumerate(lines) if i not in drop)
    with open(P, "wb") as f:
        with gzip.GzipFile(fileobj=f, mode="wb", mtime=0) as z: z.write(out.encode("utf-8"))
print(f"dropped {len(drop)} duplicate rows")
