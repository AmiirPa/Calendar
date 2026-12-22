#!/usr/bin/env python3
"""Python twin of cal/OccNorm.kt (the two must give the same key; test/occasion/occ_dedupe_gate.py checks both).
key(title): a semantic key for an occasion title — two titles with the same key on the same day are the same occasion."""
import re
_DIAC = re.compile("[\u064B-\u065F\u0670\u06D6-\u06ED\u0640]")
_MAP = str.maketrans({"ي": "ی", "ى": "ی", "ئ": "ی", "ك": "ک", "ة": "ه", "ۀ": "ه", "أ": "ا", "إ": "ا", "آ": "ا", "ٱ": "ا", "ؤ": "و",
                      "\u200c": " ", "\u200d": " ", "\u00a0": " ", "‌": " "})
for i, d in enumerate("۰۱۲۳۴۵۶۷۸۹"): _MAP[ord(d)] = str(i)
for i, d in enumerate("٠١٢٣٤٥٦٧٨٩"): _MAP[ord(d)] = str(i)
# honorifics and titles of respect (after the character folding above)
_HON = ["صلی الله علیه و اله و سلم", "صلی الله علیه و اله", "صلی الله علیه واله", "علیهم السلام", "علیهما السلام", "علیها السلام",
        "علیه السلام", "علیهاالسلام", "علیهماالسلام", "علیهمالسلام", "علیهالسلام", "سلام الله علیها", "سلام الله علیه", "رحمه الله علیه",
        "رحمه الله", "رضی الله عنه", "رضی الله عنها", "قدس سره", "عجل الله تعالی فرجه الشریف", "عجل الله فرجه", "حضرت"]
_HON = sorted({re.sub(r"\s+", " ", h) for h in _HON}, key=len, reverse=True)
_SYN = [(r"\b(?:سالروز|سالگرد)\s+", ""), (r"\b(?:میلاد|زادروز|تولد)\b", "ولادت"), (r"\b(?:رحلت|درگذشت|فوت)\b", "وفات"), (r"\bروز\s+", "")]
def key(t: str) -> str:
    s = _DIAC.sub("", t.translate(_MAP))
    s = re.sub(r"\([^()]*\)|\[[^\[\]]*\]", " ", s)              # parenthesised parts: honorific letters (ع) (س) (ص), years, sources
    s = re.sub(r"[^\w\s]", " ", s); s = re.sub(r"_", " ", s)    # punctuation
    s = re.sub(r"\s+", " ", s).strip()
    for h in _HON: s = s.replace(h, " ")
    s = re.sub(r"\s+", " ", s).strip()
    for a, b in _SYN: s = re.sub(a, b, s)
    s = re.sub(r"\b(?:ع|س|ص|ره|عج)\b", " ", s)                  # bare honorific letters left after punctuation removal
    s = re.sub(r"\s+", " ", s).strip()
    return s
