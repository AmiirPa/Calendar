# v12.1: orthographic cleanup of the extra-occasions dataset, in place on assets/v121/occ_extra.tsv.gz.
# Only mechanical, meaning-preserving fixes; anything uncertain goes to docs/occ_extra_text_review.tsv, never "fixed".
#   1 Arabic ي/ى→ی, ك→ک, Arabic-Indic digits ٠-٩→ Persian ۰-۹ (the app converts Persian↔Latin digits at display per setting)
#   2 stray bidi/format controls removed (LRM RLM LRE RLE PDF LRO RLO LRI RLI FSI PDI, ZWSP, BOM, soft hyphen); ZWNJ kept,
#     doubled ZWNJ collapsed, ZWNJ next to a space removed
#   3 ZWNJ: «می X»/«نمی X» → «می‌X» (standalone می/نمی + Persian word), «X ها/های/هایی/هایش…» → «X‌ها…», «X ترین» → «X‌ترین»,
#     «Xه ای» → «Xه‌ای» (X ending in ه, not a function word, and not followed by a vocative target → those go to review)
#   4 «Xه ی» → «Xهٔ» ONLY when «Xهٔ» or «Xه‌ی» is attested elsewhere in the corpus; otherwise listed for review
#   5 spaces: runs of spaces → one; no space before ، ؛ : . ! ؟ ? ) » ] ; no space after « ( [ ; trimmed
# Idempotent: re-running changes nothing. Exact duplicates created by the cleanup are merged (category paths united).
import gzip, re, collections, sys
P = 'assets/v121/occ_extra.tsv.gz'
lines = gzip.open(P, 'rt', encoding='utf-8').read().split('\n')
hdr = [l for l in lines if l.startswith('#')]; rows = [l.split('\t') for l in lines if l and not l.startswith('#')]
COLS = {7: 'paths', 8: 'event', 9: 'dsc', 10: 'manba'}
FA = 'آ-یۀةءأإؤئٔ'
W = '[%s\u200c]' % FA
CTRL = re.compile('[\u200e\u200f\u202a-\u202e\u2066-\u2069\u200b\ufeff\u00ad]')
FUNC = {'که', 'چه', 'نه', 'به', 'هم', 'ته', 'مه', 'اینکه', 'آنکه', 'چنانکه', 'زیرا', 'همه'}
VOC = re.compile('^(خدا|خدای|خداوند|پروردگار|رسول|پیامبر|امام|مردم|کسی|کسانی|برادر|پسر|دختر|مادر|پدر|فرزند|بنده|بندگان|علی|حسین|فاطمه|محمد|اباعبدالله|سید|مولا|ای)')
DIG = str.maketrans('٠١٢٣٤٥٦٧٨٩', '۰۱۲۳۴۵۶۷۸۹')
# attested forms for rule 4
corpus = ' '.join(r[c] for r in rows for c in (8, 9, 10) if len(r) > 10)
corpus = corpus.replace('ي', 'ی').replace('ك', 'ک')
att = set(re.findall('(%s+ه)(?:ٔ|\u200cی)(?![%s])' % (W, FA), corpus))
review = []
def fix(s, rid, col):
    o = s
    s = s.replace('ي', 'ی').replace('ى', 'ی').replace('ك', 'ک').translate(DIG)
    s = CTRL.sub('', s)
    s = re.sub('\u200c{2,}', '\u200c', s)
    s = re.sub(' +\u200c(?=[%s])' % FA, '\u200c', s)          # «تصفیه ‌خانه» → «تصفیه‌خانه» (the writer meant a join)
    s = re.sub('\u200c+(?= |$|[^%s])' % FA, '', s)              # ZWNJ before a space/punctuation/end is meaningless
    s = re.sub('(?<![%s])\u200c' % FA, '', s)
    # 3a می/نمی
    s = re.sub('(?<![%s\u200c])(ن?می) (?=[%s]{2})' % (FA, FA), lambda m: m.group(1) + '\u200c', s)
    # 3b ها/های/هایی/هایش/هایم/هایت/هایمان/هایتان/هایشان
    s = re.sub('(?<=[%s]) (ها(?:ی|یی|یش|یم|یت|یمان|یتان|یشان)?)(?![%s\u200c])' % (FA, FA), lambda m: '\u200c' + m.group(1), s)
    # 3c ترین
    s = re.sub('(?<=[%s]) (ترین)(?![%s\u200c])' % (FA, FA), lambda m: '\u200c' + m.group(1), s)
    # 3d Xه ای
    def ai(m):
        word, nxt = m.group(1), m.group(3) or ''
        if word in FUNC or len(word) < 3: return m.group(0)
        if VOC.match(nxt): review.append((rid, col, 'ه ای (ممکن است «ای» ندا باشد)', word + ' ای ' + nxt, m.string[max(0, m.start() - 30):m.end() + 30])); return m.group(0)
        return word + '\u200cای' + m.group(2) + (m.group(3) or '')
    s = re.sub('(?<![%s\u200c])(%s*ه) ای(?![%s\u200c])(\\s*)(%s*)' % (FA, W, FA, W), ai, s)
    # 4 Xه ی → Xهٔ when attested
    def hy(m):
        w = m.group(1)
        if w in att and w not in FUNC: return w + 'ٔ'
        review.append((rid, col, 'ه ی (هٔ یا ه‌ی؟ — شکل درست در متن دیده نشد)', w + ' ی', m.string[max(0, m.start() - 30):m.end() + 30])); return m.group(0)
    s = re.sub('(?<![%s\u200c])(%s+ه) ی(?![%s\u200c])' % (FA, W, FA), hy, s)
    # 5 spaces
    s = re.sub(' {2,}', ' ', s)
    s = re.sub(' +([،؛:.!؟?)»\\]])', r'\1', s)
    s = re.sub('([«(\\[]) +', r'\1', s)
    s = s.strip()
    return s
fixes = []
for r in rows:
    for c, name in COLS.items():
        if c >= len(r): continue
        if c == 7:   # category paths: only letters/controls/spaces, never ZWNJ heuristics on the structure
            n = r[c].replace('ي', 'ی').replace('ى', 'ی').replace('ك', 'ک'); n = re.sub(' {2,}', ' ', CTRL.sub('', n))
        else: n = fix(r[c], r[0], name)
        if n != r[c]: fixes.append((r[0], name, r[c], n)); r[c] = n
# merge exact duplicates produced by the cleanup
key = collections.OrderedDict(); merged = 0
for r in rows:
    k = (r[1], r[2], r[3], r[4], r[8], r[9], r[10])
    if k in key:
        g = key[k]; ps = g[7].split('¦')
        for p in r[7].split('¦'):
            if p not in ps: ps.append(p)
        g[7] = '¦'.join(ps); g[11] = g[11] or r[11]; merged += 1
    else: key[k] = r
rows = list(key.values())
# suspicious words (review only): mixed scripts, letters glued to digits, doubled words, rare near-misses of frequent words
tok = collections.Counter()
for r in rows:
    for c in (8, 9, 10): tok.update(re.findall('[%s]+' % FA, r[c]))
freq = [w for w, n in tok.items() if n >= 30 and len(w) >= 4]
byLen = collections.defaultdict(list)
for w in freq: byLen[len(w)].append(w)
def near(a):
    for L in (len(a) - 1, len(a), len(a) + 1):
        for b in byLen.get(L, []):
            if b == a: continue
            if L == len(a):
                d = [i for i in range(L) if a[i] != b[i]]
                if len(d) == 1: return b
                if len(d) == 2 and d[1] == d[0] + 1 and a[d[0]] == b[d[1]] and a[d[1]] == b[d[0]]: return b
            else:
                s, t = (a, b) if len(a) < len(b) else (b, a)
                for i in range(len(t)):
                    if t[:i] + t[i + 1:] == s: return b
    return None
seen = set()
for r in rows:
    for c, name in ((8, 'event'), (9, 'dsc'), (10, 'manba')):
        t = r[c].replace('\\n', '  ')   # stored newlines are the two characters \\n — not Latin text
        for m in re.finditer('[A-Za-z]+[%s]+|[%s]+[A-Za-z]+' % (FA, FA), t): review.append((r[0], name, 'خط مختلط لاتین/فارسی', m.group(0), t[max(0, m.start() - 30):m.end() + 30]))
        for m in re.finditer('[%s][0-9۰-۹]|[0-9۰-۹][%s]' % (FA, FA), t): review.append((r[0], name, 'حرف چسبیده به عدد (کد باقی‌مانده؟)', m.group(0), t[max(0, m.start() - 30):m.end() + 30]))
        for m in re.finditer('(?<![%s\u200c])([%s]{2,}) \\1(?![%s\u200c])' % (FA, FA, FA), t):
            if m.group(1) not in ('به', 'یا', 'و'): review.append((r[0], name, 'واژه‌ی تکراری', m.group(0), t[max(0, m.start() - 30):m.end() + 30]))
        for w in re.findall('[%s]+' % FA, t):
            if tok[w] == 1 and len(w) >= 4 and (w, r[0]) not in seen:
                b = near(w)
                if b and tok[b] >= 20 * max(1, tok[w]): seen.add((w, r[0])); review.append((r[0], name, 'احتمال غلط تایپی (نزدیک به «%s» با %d بار)' % (b, tok[b]), w, t[:160]))
with gzip.open(P, 'wt', encoding='utf-8', compresslevel=9) as f:
    f.write('\n'.join(hdr + ['\t'.join(r) for r in rows]) + '\n')
def esc(x): return x.replace('\t', ' ').replace('\n', '\\n')
with open('docs/occ_extra_text_fixes.tsv', 'w', encoding='utf-8') as f:
    f.write('id\tfield\tbefore\tafter\n'); [f.write('\t'.join(map(esc, x)) + '\n') for x in fixes]
with open('docs/occ_extra_text_review.tsv', 'w', encoding='utf-8') as f:
    f.write('id\tfield\treason\tword\tcontext\n'); [f.write('\t'.join(map(lambda v: esc(str(v)), x)) + '\n') for x in review]
print('fields changed', len(fixes), 'entries', len(rows), 'merged dups', merged, 'review', len(review))
print(collections.Counter(x[2].split(' (')[0] for x in review).most_common())
