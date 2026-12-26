#!/usr/bin/env python3
"""v13.1.2 text fixes in assets/v121/occ_extra.tsv.lzma (was .tsv.gz), each checked against a named source before it is applied (idempotent).
1. Rajab tasbih (row 343, «خواندن سبحان الاله الجلیل … در ماه رجب») ended mid-word «وَ هُوَ لَهُ أَهْل». Mafatih al-Jinan, Shaykh Abbas Qumi,
   bab 2, fasl 1 (a'mal of Rajab): «… سُبْحَانَ مَنْ لَبِسَ الْعِزَّ وَ هُوَ لَهُ أَهْلٌ» — Mu'assasat al-A'lami edition p. 181
   (https://alhassanain.org/arabic/?com=book&id=1194&page=181) and https://persianquran.com/en/duas/mafatih/73/ (tanween ٌ restored)."""
import gzip, os, sys
R = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
P = f"{R}/assets/v121/occ_extra.tsv.lzma"   # v13.1.7: stored LZMA (tools/size/lzma_assets.py), was .tsv.gz
sys.path.insert(0, f"{R}/tools/size"); from lzma_assets import pack, unpack
FIXES = [("343", "\u0648\u064e \u0647\u064f\u0648\u064e \u0644\u064e\u0647\u064f \u0623\u064e\u0647\u0652\u0644\t", "\u0648\u064e \u0647\u064f\u0648\u064e \u0644\u064e\u0647\u064f \u0623\u064e\u0647\u0652\u0644\u064c\t")]   # «وَ هُوَ لَهُ أَهْل» → «… أَهْلٌ»
def main():
    lines = unpack(open(P, "rb").read()).decode("utf-8").split("\n"); n = 0
    for i, l in enumerate(lines):
        for rid, old, new in FIXES:
            if l.startswith(rid + "\t") and old in l: lines[i] = l.replace(old, new); n += 1
    if n:
        open(P, "wb").write(pack("\n".join(lines).encode("utf-8")))
    ok = all(any(l.startswith(rid + "\t") and new in l for l in lines) for rid, _, new in FIXES)
    print(f"applied {n}; all fixes present: {ok}"); sys.exit(0 if ok else 1)
if __name__ == "__main__": main()
