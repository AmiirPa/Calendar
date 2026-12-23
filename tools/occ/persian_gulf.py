#!/usr/bin/env python3
"""Owner rule (2026-12-22): the false name for the Persian Gulf never appears in the app, in any language.
assets/v121/occ_extra.tsv.gz had 3 rows that carried it (idempotent fix, run from the repo root or anywhere):
  5924 (1337/05/13, Iran's protest to the new Iraqi regime) — kept, reworded without the false name;
  6040 (1339/05/23, Arab League announces it will use the false name) — removed (the item is about adopting that name);
  6323 (1342/05/23, first use of the false name in Arab League documents) — removed (same reason).
Exit 1 if any banned form is still present."""
import gzip, os, re, sys
R = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
P = f"{R}/assets/v121/occ_extra.tsv.gz"
BAN = re.compile("خلیج عربی|خليج عربي|الخليج العربي|خلیج العربی|Arabian Gulf", re.I)
REWORD = {"5924": "اعتراض شدید دولت ایران به رژیم جدید عراق در برابر تلاش برای تغییر نام خلیج فارس"}
DROP = {"6040", "6323"}
def main():
    lines = gzip.open(P, "rt", encoding="utf-8").read().split("\n"); out = []; n = 0
    for l in lines:
        rid = l.split("\t", 1)[0]
        if rid in DROP: n += 1; continue
        if rid in REWORD and BAN.search(l):
            p = l.split("\t"); p[8] = REWORD[rid]; l = "\t".join(p); n += 1
        out.append(l)
    if n:
        with open(P, "wb") as f:
            with gzip.GzipFile(fileobj=f, mode="wb", mtime=0) as z: z.write("\n".join(out).encode("utf-8"))
    left = [l[:60] for l in out if BAN.search(l)]
    print(f"changed {n}; banned forms left: {len(left)}"); sys.exit(1 if left else 0)
if __name__ == "__main__": main()
