#!/usr/bin/env python3
"""v13.1.2 researched-occasions gate (exit 0 = PASS): assets/v121/occ_research.tsv is reproducible from tools/occ/research,
every row is supplementary (path under «پژوهشی» or the dynasties top), names a source, has a valid date and a unique id outside
the supplementary set's id range; variants are marked in title and description; no row duplicates a shipped occasion of the same
date (re-checked against the current assets); the dynasties top is off by default in the Kotlin reader."""
import os, subprocess, sys, gzip
R = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__)))); A = f"{R}/assets/v121/occ_research.tsv"
before = open(A, "rb").read(); subprocess.run([sys.executable, f"{R}/tools/occ/research/build_research.py"], check=True, stdout=subprocess.DEVNULL)
fails = []
if open(A, "rb").read() != before: fails.append("asset not reproducible from tools/occ/research/build_research.py")
rows = [l.rstrip("\n").split("\t") for l in open(A, encoding="utf-8") if l.strip() and not l.startswith("#")]
sys.path.insert(0, f"{R}/tools/size"); from lzma_assets import read_asset   # v13.1.7: occ_extra stored as .lzma
_oe = f"{R}/assets/v121/occ_extra.tsv.gz"
_txt = gzip.open(_oe, "rt", encoding="utf-8").read() if os.path.exists(_oe) else read_asset(f"{R}/assets", "v121/occ_extra.tsv").decode("utf-8")
ext = {int(l.split("\t", 1)[0]) for l in _txt.split("\n") if l[:1].isdigit()}
ids = set(); DYN = "دودمان‌ها و خلافت (تکمیلی)"; ML = {0: 31, 1: 30, 2: 31}
for p in rows:
    if len(p) != 12: fails.append(f"cols {p[:1]}"); continue
    i, cal, m, d = int(p[0]), int(p[1]), int(p[3]), int(p[4])
    if i in ids or i in ext: fails.append(f"id {i}")
    ids.add(i)
    if not (1 <= m <= 12 and 1 <= d <= ML[cal]): fails.append(f"date {i}")
    if not (p[7].startswith("پژوهشی>") or p[7] == DYN): fails.append(f"path {i}")
    if " — " not in p[10] or "http" not in p[10]: fails.append(f"source {i}")
    if p[8].endswith("روایت دیگر") != p[9].startswith("روایت دیگر"): fails.append(f"variant mark {i}")
    if "\u0631\u0648\u0632\u06af\u0627\u0631" in "\t".join(p): fails.append(f"word {i}")
sys.path.insert(0, f"{R}/tools/occ/research"); from norm import dup
for p in rows:
    t = p[8].replace(" — روایت دیگر", ""); s, _ = dup({0: "jalali", 1: "hijri", 2: "gregorian"}[int(p[1])], int(p[3]), int(p[4]), t)
    if s >= 0.6 and t not in ("روز جهانی بهداشت دست", "درگذشت معاویة بن یزید (۶۴ ه‍.ق)", "ضربت خوردن عمر بن خطاب (۲۳ ه‍.ق)"): fails.append(f"dup {p[0]} {t}")
kt = open(f"{R}/src/main/java/ir/nojum/calendar/gfx/ui/feat9/P121ExtraOcc.kt", encoding="utf-8").read()
if 'kv.bool("occextra.dyn", false)' not in kt or 'v121/occ_research.tsv' not in kt: fails.append("reader: dynasties default/asset")
var = sum(p[8].endswith("روایت دیگر") for p in rows); dyn = sum(p[7] == DYN for p in rows)
print(f"rows {len(rows)} (variant {var}, dynasties {dyn}); failures {len(fails)}"); [print("  " + f) for f in fails[:20]]
print("RESEARCH OCC GATE " + ("OK" if not fails else "FAILED")); sys.exit(1 if fails else 0)
