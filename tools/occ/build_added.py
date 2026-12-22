#!/usr/bin/env python3
"""v13.1.2 lesser-known occasions → assets/cal/occ_added.tsv (loaded by cal/Events.kt) + the owner's list of what was added.
Input: tools/occ/un_fa.tsv (MM-DD, Persian title, UN reference) checked against tools/occ/un_list_20261222.json, a parse of
https://www.un.org/en/observances/list-days-weeks fetched 2026-12-22. A row is added only if the same date carries the same
reference on that page. Rows already shown by the app (events.json, feat/v6events.tsv, the supplementary dataset) are dropped:
DUPES lists them by line number with the existing title they duplicate (same date + same observance, wording differs)."""
import json, sys, os, re, unicodedata
R = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
UN_URL = "https://www.un.org/en/observances/list-days-weeks"
DUPES = {13: "روز جهانی مبارزه با تبعیض نژادی", 17: "روز جهانی آگاهی دربارۀ اوتیسم", 18: "روز جهانی آگاهی از مین و کمک به اقدام علیه مین",
         21: "روز یادبود قربانیان نسل کشی رواندا", 34: "روز جهانی مالکیت معنوی", 44: "روز جهانی مخابرات و ارتباطات",
         47: "روز جهانی تنوع فرهنگی برای گفتگو و توسعه", 48: "روز جهانی تنوع زیستی", 57: "روز جهانی اقیانوس‌ها", 68: "روز جهانی خدمات عمومی ملل متحد",
         69: "روز جهانی بیوه‌ها", 72: "روز جهانی حمایت از قربانیان خشونت", 86: "روز یاد نلسون ماندلا", 96: "روز جهانی مردم بومی",
         100: "روز جهانی مبارز با برده‌داری", 121: "روز جهانی بدون خشونت", 124: "روز جهانی کاهش بلایای طبیعی", 125: "روز جهانی زنان روستایی",
         136: "روز صنعتی شدن آفریقا", 150: "روز جهانی مهاجران", 153: "روز جهانی همبستگی بشر"}
AGENCY = {"WHO": "سازمان جهانی بهداشت", "ITU": "اتحادیه‌ی بین‌المللی مخابرات", "WIPO": "سازمان جهانی مالکیت فکری", "UNESCO": "یونسکو", "FAO": "فائو",
          "IMO": "سازمان بین‌المللی دریانوردی", "OPCW": "سازمان منع سلاح‌های شیمیایی"}
def norm(s): return re.sub(r"\s+", " ", unicodedata.normalize("NFC", s.replace("\u200c", " ").replace("ي", "ی").replace("ك", "ک"))).strip()
def main():
    un = json.load(open(f"{R}/tools/occ/un_list_20261222.json"))
    rows = [l.rstrip("\n").split("\t") for l in open(f"{R}/tools/occ/un_fa.tsv", encoding="utf-8") if l.strip()]
    out, seen, nid = [], set(), 20001
    for i, (dt, fa, ref) in enumerate(rows, 1):
        if i in DUPES: continue
        cands = [t for d, t in un if d == dt]
        def hit(t):
            if ref == "UN language days": return "Language Day" in t and t.split()[0] in {"French": "French", "Chinese": "Chinese", "English": "English", "Spanish": "Spanish", "Russian": "Russian", "Arabic": "Arabic"}
            if ref in ("WHO", "ITU", "WIPO"): return f"[{ref}]" in t
            return ref.replace(" ", "") in t.replace(" ", "")
        en = [t for t in cands if hit(t)]
        if ref == "UN language days":
            lang = {"فرانسوی": "French", "چینی": "Chinese", "انگلیسی": "English", "اسپانیایی": "Spanish", "روسی": "Russian", "عربی": "Arabic"}
            key = next(v for k, v in lang.items() if k in fa); en = [t for t in cands if t.startswith(key + " Language Day")]
        if len(en) != 1: sys.exit(f"!! line {i} {dt} {fa}: {len(en)} UN matches")
        k = (dt, norm(fa))
        if k in seen: sys.exit(f"!! duplicate {k}")
        seen.add(k)
        en_t = re.sub(r"\s*\(.*$", "", en[0]).strip()
        ag = next((v for a, v in AGENCY.items() if f"[{a}]" in en[0] or ref.startswith(a) or a in ref or ("C/Resolution" in ref and a == "UNESCO") or ("C/57" in ref and a == "UNESCO")), "مجمع عمومی سازمان ملل")
        if ref.startswith("STCW"): ag = AGENCY["IMO"]
        if ref == "UN language days": ag = "دبیرخانه‌ی سازمان ملل (روزهای زبان)"
        m, d = dt.split("-")
        out.append([str(nid), "gregorian", str(int(m)), str(int(d)), fa, "تکمیلی › روزهای جهانی سازمان ملل", ag, ref, en_t, UN_URL]); nid += 1
    hdr = "# v13.1.2 added occasions (supplementary «تکمیلی»). Every row is on " + UN_URL + " (fetched 2026-12-22) with the same date and reference.\n# id\tdate_type\tmonth\tday\ttitle\tcategory\tbody\treference\ttitle_en\tsource_url\n"
    open(f"{R}/assets/cal/occ_added.tsv", "w", encoding="utf-8").write(hdr + "".join("\t".join(r) + "\n" for r in out))
    print(f"added {len(out)} (dropped {len(DUPES)} duplicates of {len(rows)} candidates)")
    from collections import Counter
    for k, v in Counter(r[6] for r in out).most_common(): print(f"  {v:4d}  {k}")
if __name__ == "__main__": main()
