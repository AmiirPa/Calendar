"""Latin -> Persian-script transliteration for foreign place names that have no Persian exonym.

Two layers:
 1. WORD DICTIONARY learned from real pairs (GeoNames 'fa' alternate names + Wikidata fa labels): every
    (Latin name, Persian name) pair with the same number of words votes for word->word renderings
    ('Saint'->'سن', 'San'->'سان', 'Lake'->'دریاچه' is NOT learned because only same-position words vote and
    common nouns are filtered by a minimum vote share). Used only when the winning form has >=3 votes and >=60 %.
 2. RULES per source-language family (country -> family), following the usual Persian conventions
    (initial a->آ, internal a->ا, e mostly unwritten inside a word, i->ی, o/u->و, French silent finals, Spanish
    j->خ / ll->ی, Italian c(e,i)->چ, German sch->ش / z->تس / ei->ای ...).
Output is marked 'آوانگاری' in the app (flag bit 2) and listed in docs/places_translit.tsv.
"""
import unicodedata, re, collections

FAM = {}
for cc in 'ES MX AR CO CL PE VE EC BO PY UY CR PA GT HN SV NI DO CU PR GQ'.split(): FAM[cc] = 'es'
for cc in 'PT BR AO MZ CV GW ST TL'.split(): FAM[cc] = 'pt'
for cc in 'IT SM VA'.split(): FAM[cc] = 'it'
for cc in 'FR MC BE LU HT SN CI ML BF NE TD GN BJ TG CM GA CG CD CF MG DJ KM RE GP MQ GF PF NC YT PM BL MF WF BI RW'.split(): FAM[cc] = 'fr'
for cc in 'DE AT CH LI'.split(): FAM[cc] = 'de'
for cc in 'NL SR AW CW SX BQ'.split(): FAM[cc] = 'nl'
for cc in 'TR AZ TM'.split(): FAM[cc] = 'tr'
for cc in 'PL CZ SK HR SI RS BA ME HU LT LV EE AL'.split(): FAM[cc] = 'eu'
for cc in 'CN TW SG'.split(): FAM[cc] = 'zh'
for cc in 'RO MD'.split(): FAM[cc] = 'ro'
for cc in ['IR']: FAM[cc] = 'fa'
for cc in 'SE NO DK FI IS FO AX SJ'.split(): FAM[cc] = 'nord'
for cc in 'SA AE QA BH KW OM YE IQ SY JO LB PS EG LY TN DZ MA MR SD SO'.split(): FAM[cc] = 'ar'

SPECIAL = {'ı': 'i', 'ø': 'o', 'ß': 'ss', 'æ': 'ae', 'œ': 'oe', 'đ': 'd', 'ł': 'l', 'ð': 'd', 'þ': 'th', 'ħ': 'h',
           'ñ': 'ny', 'ç': 'ch', 'ş': 'sh', 'ș': 'sh', 'ţ': 'ts', 'ț': 'ts', 'š': 'sh', 'ž': 'zh', 'č': 'ch',
           'ć': 'ch', 'ğ': 'gh', 'å': 'o', 'ä': 'e', 'ö': 'o', 'ü': 'u', 'ő': 'o', 'ű': 'u', 'ř': 'rzh', 'ě': 'ye', 'ə': 'a', 'û': 'u', 'ı': 'i'}

def fold(s, fam):
    s = s.lower()
    out = []
    for ch in s:
        if fam == 'fr' and ch == 'ç': out.append('s'); continue
        if fam == 'pt' and ch == 'ç': out.append('s'); continue
        if fam == 'pt' and ch in 'ãõ': out.append('a' if ch == 'ã' else 'o'); out.append('n'); continue
        if fam == 'tr' and ch == 'ğ': continue
        if fam == 'tr' and ch == 'ö': out.append('o'); continue
        if fam == 'tr' and ch == 'ü': out.append('u'); continue
        if ch in SPECIAL: out.append(SPECIAL[ch]); continue
        d = unicodedata.normalize('NFKD', ch)
        base = ''.join(c for c in d if not unicodedata.combining(c))
        out.append(base if base else ch)
    return ''.join(out)

V = set('aeiouy')
# multi-letter tokens per family, longest first; values are (initial, internal, final) Persian renderings or one string
COMMON = [('sch', 'ش'), ('tch', 'چ'), ('ch', 'چ'), ('sh', 'ش'), ('zh', 'ژ'), ('kh', 'خ'), ('gh', 'غ'), ('ph', 'ف'), ('th', 'ت'),
          ('ck', 'ک'), ('qu', 'کو'), ('ts', 'تس'), ('dj', 'ج'), ('dzh', 'ج'), ('tz', 'تس'), ('x', 'کس'), ('q', 'ق'),
          ('b', 'ب'), ('c', 'ک'), ('d', 'د'), ('f', 'ف'), ('g', 'گ'), ('h', 'ه'), ('j', 'ج'), ('k', 'ک'), ('l', 'ل'), ('m', 'م'),
          ('n', 'ن'), ('p', 'پ'), ('r', 'ر'), ('s', 'س'), ('t', 'ت'), ('v', 'و'), ('w', 'و'), ('z', 'ز'), ('y', 'ی')]
FAMRULES = {
    'es': [('ll', 'ی'), ('ch', 'چ'), ('j', 'خ'), ('h', ''), ('qu', 'ک'), ('gu', 'گ'), ('z', 'ث'), ('ny', 'نی')],
    'pt': [('lh', 'لی'), ('nh', 'نی'), ('ch', 'ش'), ('j', 'ژ'), ('h', ''), ('qu', 'ک'), ('gu', 'گ'), ('x', 'ش')],
    'it': [('gli', 'لی'), ('gn', 'نی'), ('sci', 'ش'), ('sce', 'شه'), ('cci', 'چ'), ('cce', 'چه'), ('ch', 'ک'), ('gh', 'گ'), ('h', ''), ('z', 'تس')],
    'fr': [('eaux', 'و'), ('eau', 'و'), ('aux', 'و'), ('ou', 'و'), ('oi', 'وا'), ('au', 'و'), ('ch', 'ش'), ('gn', 'نی'), ('j', 'ژ'), ('h', ''),
           ('qu', 'ک'), ('gu', 'گ'), ('ai', 'ه'), ('ei', 'ه'), ('eu', 'و'), ('ill', 'ی')],
    'de': [('sch', 'ش'), ('tsch', 'چ'), ('ch', 'خ'), ('ei', 'ای'), ('ie', 'ی'), ('eu', 'وی'), ('au', 'او'), ('j', 'ی'), ('z', 'تس'),
           ('w', 'و'), ('v', 'ف'), ('sp', 'شپ'), ('st', 'شت'), ('qu', 'کو'), ('ck', 'ک'), ('ae', 'ه'), ('oe', 'و'), ('ue', 'و')],
    'nl': [('oo', 'و'), ('ee', 'ی'), ('ij', 'ای'), ('ui', 'او'), ('oe', 'و'), ('sch', 'سخ'), ('ch', 'خ'), ('g', 'خ'), ('j', 'ی'), ('w', 'و'), ('v', 'و')],
    'tr': [('c', 'ج'), ('j', 'ژ')],
    'eu': [('sz', 'ش'), ('cz', 'چ'), ('rz', 'ژ'), ('cs', 'چ'), ('zs', 'ژ'), ('gy', 'ج'), ('ny', 'نی'), ('ly', 'ی'), ('j', 'ی'),
           ('c', 'تس'), ('w', 'و'), ('dz', 'دز')],
    'nord': [('sj', 'ش'), ('skj', 'ش'), ('kj', 'ش'), ('j', 'ی'), ('aa', 'او')],
    'ar': [('dh', 'ذ'), ('aa', 'ا'), ('ee', 'ی'), ('ou', 'و'), ('oo', 'و'), ('q', 'ق'), ('j', 'ج')],
    'zh': [('zh', 'ج'), ('ch', 'چ'), ('sh', 'ش'), ('x', 'ش'), ('q', 'چ'), ('c', 'تس'), ('ang', 'انگ'), ('eng', 'نگ'), ('ong', 'ونگ'), ('ui', 'وی'), ('ao', 'او'), ('ai', 'ای'), ('ei', 'ی'), ('ou', 'و'), ('ia', 'یا'), ('ie', 'یه'), ('uo', 'وو'), ('z', 'ز')],
    'ro': [('ch', 'ک'), ('gh', 'گ'), ('j', 'ژ')],
    'fa': [('eh', 'ه'), ('ah', 'ه'), ('ow', 'و'), ('ey', 'ی'), ('ei', 'ی'), ('ou', 'و'), ('oo', 'و'), ('ee', 'ی'), ('aa', 'ا'), ('q', 'ق'), ('x', 'خ'), ('dj', 'ج'), ('c', 'ج')],
    'en': [('ough', 'او'), ('igh', 'ای'), ('ee', 'ی'), ('ea', 'ی'), ('oo', 'و'), ('ou', 'او'), ('ow', 'او'), ('wh', 'و'), ('ck', 'ک'),
           ('y', 'ی')],
}

def _toks(fam):
    d = {}
    for k, v in COMMON: d[k] = v
    for k, v in FAMRULES.get(fam, []): d[k] = v
    return sorted(d.items(), key=lambda kv: -len(kv[0]))

TOKS = {f: _toks(f) for f in list(FAMRULES) + ['en']}

def word(w, fam):
    """transliterate one folded Latin word"""
    if not w: return ''
    if w.isdigit(): return w
    toks = TOKS.get(fam, TOKS['en'])
    if fam == 'fr':
        # silent finals
        w2 = re.sub(r'(?<=[a-z])(es|e|s|t|d|x|z)$', '', w) if len(w) > 3 else w
        if w2 and w2[-1] not in V and w.endswith('e') and not w.endswith('ee'): pass
        w = w2 or w
    out = []
    i = 0; n = len(w)
    while i < n:
        ch = w[i]
        hit = None
        for k, v in toks:
            if len(k) >= 2 and w.startswith(k, i) and not (k == 'ch' and fam == 'it' and i + 2 < n and w[i + 2] not in 'ei' and False):
                hit = (k, v); break
        if hit and not (hit[0][0] in 'cg' and hit[0] in ('ch', 'gh') and False):
            k, v = hit
            if fam in ('es', 'it', 'pt', 'fr') and k in ('qu', 'gu') and not (i + 2 < n and w[i + 2] in 'ei'): hit = None
        if hit:
            k, v = hit
            if i == 0 and v and v[0] in 'و' and k[0] in 'aeiou': v = 'ا' + v
            if i == 0 and v == 'ی' and k[0] in 'aeiouy': v = 'ای'
            if i == 0 and v == 'ه' and k[0] in 'aeiou': v = 'ا'
            if not (out and out[-1] == v): out.append(v)
            i += len(k); continue
        if ch in V and not (ch == 'y' and i + 1 < n and w[i + 1] in V):
            # vowels
            first = (i == 0); last = (i == n - 1)
            nxt = w[i + 1] if i + 1 < n else ''
            if fam in ('fr',) and ch == 'e' and not first and not last: i += 1; continue
            if ch == 'a' and fam == 'fa' and not first:
                out.append('ا' if last else '')
            elif ch == 'a':
                if first: out.append('آ')
                else: out.append('ا')
            elif ch == 'e':
                if first: out.append('ا')
                elif last: out.append('ه' if fam in ('es', 'it', 'pt', 'de', 'nl', 'eu', 'tr', 'nord') else '')
                else: out.append('')
            elif ch in 'iy':
                if fam in ('it', 'es') and i > 0 and w[i - 1] in 'cg' and nxt in 'aou' and not first: pass  # ci+a -> چا
                elif first: out.append('ای')
                else: out.append('ی')
            elif ch in 'ou':
                if fam in ('es', 'pt', 'fr') and ch == 'u' and i > 0 and w[i - 1] in 'gq' and nxt in 'ei': pass
                elif first: out.append('او')
                elif out and out[-1] in ('و', 'او'): pass
                else: out.append('و')
            i += 1; continue
        # context consonants
        nxt = w[i + 1] if i + 1 < n else ''
        if ch == 'c' and nxt in ('e', 'i', 'y'):
            out.append({'it': 'چ', 'es': 'س', 'pt': 'س', 'fr': 'س', 'eu': 'تس', 'de': 'تس', 'tr': 'ج', 'ro': 'چ', 'zh': 'تس'}.get(fam, 'س')); i += 1; continue
        if ch == 'g' and nxt in ('e', 'i', 'y') and fam != 'eu' and not w[i:i + 3] in ('gli',) and not w[i:i + 2] == 'gy':
            if fam not in ('de', 'nl', 'nord', 'tr', 'ar', 'zh'):
                out.append({'it': 'ج', 'es': 'خ', 'pt': 'ژ', 'fr': 'ژ', 'ro': 'ج'}.get(fam, 'ج')); i += 1; continue
        if ch == 'h' and fam == 'fa' and i == n - 1 and out and out[-1] == '': i += 1; continue
        if ch == 's' and fam in ('de',) and i == 0 and nxt in V: out.append('ز'); i += 1; continue
        if ch == 's' and fam in ('pt', 'fr', 'de') and 0 < i < n - 1 and w[i - 1] in V and nxt in V: out.append('ز'); i += 1; continue
        for k, v in toks:
            if w.startswith(k, i):
                if out and out[-1] == v: pass   # doubled consonant
                else: out.append(v)
                i += len(k); break
        else:
            i += 1
    r = ''.join(out)
    r = r.replace('یی', 'ی') if fam == 'es' else r
    # Persian words do not start with s+consonant: Stuttgart -> اشتوتگارت, Spring -> اسپرینگ
    if len(r) > 1 and r[0] in 'سش' and r[1] not in 'اآویه' and w[:1] == 's' and len(w) > 1 and w[1] not in V:
        r = 'ا' + r
    # a word may not start with a bare vowel letter sequence that collides; ensure non-empty
    return r

def translit(name, cc):
    fam = FAM.get(cc, 'en')
    s = fold(name, fam)
    if fam == 'fa': s = re.sub(r'-e\b', ' ', s)
    words = re.findall(r"[a-z0-9]+", s.replace("'", ''))
    if fam == 'fa': words = [w for w in words if w != 'e']
    return ' '.join(x for x in (word(w, fam) for w in words) if x)

class Dict:
    """word dictionary learned from (latin, persian) pairs"""
    def __init__(self):
        self.v = collections.defaultdict(collections.Counter)
    def learn(self, lat, fa):
        lw = re.findall(r"[a-z0-9]+", fold(lat, 'en').replace("'", ''))
        fw = fa.replace('\u200c', '\u200c').split()
        if len(lw) != len(fw) or not lw: return
        for a, b in zip(lw, fw): self.v[a][b] += 1
    def get(self, w):
        c = self.v.get(w)
        if not c: return None
        b, k = c.most_common(1)[0]
        tot = sum(c.values())
        return b if k >= 3 and k >= 0.6 * tot else None
    def render(self, lat, cc):
        fam = FAM.get(cc, 'en')
        s = fold(lat, fam)
        ws = re.findall(r"[a-z0-9]+", fold(lat, 'en').replace("'", ''))
        ws2 = re.findall(r"[a-z0-9]+", s.replace("'", ''))
        if len(ws) != len(ws2): ws = ws2
        out = []; learned = 0
        for a, b in zip(ws, ws2):
            g = self.get(a)
            if g: out.append(g); learned += 1
            else:
                t = word(b, fam)
                if t: out.append(t)
        return ' '.join(out), learned

if __name__ == '__main__':
    for n, cc in [('Springfield', 'US'), ('Guadalajara', 'MX'), ('Bordeaux', 'FR'), ('Freiburg im Breisgau', 'DE'), ('Civitavecchia', 'IT'),
                  ('Gaziantep', 'TR'), ('Szczecin', 'PL'), ('Sevilla', 'ES'), ('Lyon', 'FR'), ('Zürich', 'CH'), ('Bergen', 'NO'),
                  ('Houston', 'US'), ('Porto Alegre', 'BR'), ('Utrecht', 'NL'), ('Al Ain', 'AE'), ('Oaxaca', 'MX'), ('Genova', 'IT')]:
        print(n, cc, translit(n, cc))
