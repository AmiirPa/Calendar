import os as _os; NJ_ROOT = _os.environ.get('NJ_ROOT') or _os.path.abspath(_os.path.join(_os.path.dirname(_os.path.abspath(__file__)), '../..'))
"""Display normalization + spelling-variant tests for Persian place names (v12.0.13 #55)."""
import re, sys
sys.path.insert(0, NJ_ROOT + '/tools/places')
from norm import faKey, skelFa, skelLat
HARAKAT = re.compile('[\u064B-\u065F\u0670\u0640\u06D6-\u06ED]')
def disp(s):
    """orthographic display cleanup only (no spelling change): Arabic ي/ى/ك/ة(non-final kept)/٤.. -> Persian, harakat & tatweel
    removed, word-final hamza-yeh ئ (NGA/GNS romanization artefact) -> ی, spaces collapsed."""
    if not s: return s
    s = s.replace('ي', 'ی').replace('ى', 'ی').replace('ك', 'ک').replace('\u200f', '').replace('\u200e', '')
    s = HARAKAT.sub('', s)
    s = re.sub(r'ئ(?=$|[\s\u200c])', 'ی', s)
    s = re.sub(r'\u200c+', '\u200c', s)
    s = re.sub(r'\s*\u200c\s*', '\u200c', s)
    s = re.sub(r'\s*/\s*', ' / ', s)
    s = re.sub(r'\(\s+', '(', s); s = re.sub(r'\s+\)', ')', s)
    s = re.sub(r'\s+', ' ', s).strip(' \u200c/_-')
    return s
GROUPS = ['اآعأإ', 'زذضظ', 'سصث', 'تط', 'هح', 'قغ']
G = {}
for i, g in enumerate(GROUPS):
    for ch in g: G[ch] = i
def letters(s):
    return [ch for ch in disp(s) if ch not in ' \u200c-']
def variant(a, b, madda_only=False):
    """True when b is a spelling variant of a: same letters except substitutions inside one homophone group
    (ز/ذ/ض/ظ, س/ص/ث, ت/ط, ه/ح, ا/آ/ع, ق/غ) — word spacing/ZWNJ may differ. madda_only: only ا<->آ allowed."""
    x, y = letters(a), letters(b)
    if len(x) != len(y) or x == y: return False
    for p, q in zip(x, y):
        if p == q: continue
        if madda_only:
            if {p, q} != {'ا', 'آ'}: return False
        elif G.get(p, -1) < 0 or G.get(p) != G.get(q, -2): return False
    return True
def spacing_only(a, b):
    return disp(a) != disp(b) and letters(a) == letters(b)
ABAD = re.compile(r'(?:(?<=[\s\u200c])|^)اباد(?=$|[\s\u200c])')
def fix_abad(s):
    """standalone word «اباد» (after a space/ZWNJ) is always «آباد» in Persian toponyms (Farhangestan orthography: آ is written)."""
    return ABAD.sub('آباد', s)
def transfer(cur, src):
    """apply src's letters onto cur's word spacing (cur and src are variant() of each other)."""
    s = [ch for ch in disp(src) if ch not in ' \u200c-']
    out = []; k = 0
    for ch in disp(cur):
        if ch in ' \u200c-': out.append(ch)
        else: out.append(s[k]); k += 1
    return ''.join(out)
def madda_count(s): return disp(s).count('آ')
