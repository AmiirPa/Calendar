#!/usr/bin/env python3
"""v13.1.2 researched lesser-known occasions → assets/v121/occ_research.tsv (read by gfx/ui/feat9/P121ExtraOcc.kt with the supplementary set).
Pipeline (all in this folder, reproducible, no network):
  build_existing.py  every occasion the app already ships (events.json, shia_occ, occ_added, feat extras, v6events, occ_extra, occasions_desc)
  finalize.py        the sourced rows of official/religious/ancient/intl/astro/extras.py minus anything the app already has
                     (same calendar date, normalised-title similarity ≥ 0.6) → occ_research.tsv (source table) + dedupe_log.tsv
  build_research.py  (this) → the 12-column supplementary format: id, cal (0 jalali/1 hijri/2 gregorian), year 0, month, day, repeat 1,
                     order -1, category path, title, description, source, flag.
Every row is supplementary «تکمیلی», never a holiday. Rows whose date differs between sources stay «روایت دیگر» with both sources in the note.
Rows of «تاریخی › دودمان‌ها و خلافت» get their own top category DYN; the rest sit under «پژوهشی» (shown after the «تکمیلی» badge), which the app keeps off unless the user turns it on."""
import os, subprocess, sys
HERE = os.path.dirname(os.path.abspath(__file__)); ROOT = os.path.dirname(os.path.dirname(os.path.dirname(HERE)))
OUT = f"{ROOT}/assets/v121/occ_research.tsv"
DYN = "دودمان‌ها و خلافت (تکمیلی)"; TOP = "پژوهشی"; DYN_CAT = "تاریخی › دودمان‌ها و خلافت"
CAL = {"jalali": 0, "hijri": 1, "gregorian": 2}; ID0 = 900001
def main():
    if "--no-dedupe" not in sys.argv:
        for s in ("build_existing.py", "finalize.py"): subprocess.run([sys.executable, f"{HERE}/{s}"], check=True, stdout=subprocess.DEVNULL)
    rows = [l.rstrip("\n").split("\t") for l in open(f"{HERE}/occ_research.tsv", encoding="utf-8")][1:]
    out = ["# v13.1.2 researched supplementary occasions «تکمیلی» (not holidays), built by tools/occ/research/build_research.py; each row names its source.",
           "# id\tcal\tyear\tmonth\tday\trepeat\torder\tpath\ttitle\tdescription\tsource\tflag"]
    for i, r in enumerate(rows):
        dt, m, d, title, cat, src, det, conf, note = (r + [""] * 9)[:9]
        assert dt in CAL and conf in ("high", "variant") and src and det, r
        path = DYN if cat == DYN_CAT else TOP + ">" + cat.replace(" › ", ">")
        t = title + (" — روایت دیگر" if conf == "variant" else "")
        desc = ("روایت دیگر (منابع درباره‌ی تاریخ اختلاف دارند): " if conf == "variant" else "") + note
        out.append("\t".join(str(x).replace("\t", " ") for x in (ID0 + i, CAL[dt], 0, int(m), int(d), 1, -1, path, t, desc.strip(), f"{src} — {det}", "")))
    open(OUT, "w", encoding="utf-8").write("\n".join(out) + "\n")
    print(f"{len(rows)} rows → {os.path.relpath(OUT, ROOT)}")
if __name__ == "__main__": main()
