#!/usr/bin/env python3
import os as _os; NJ_ROOT = _os.environ.get('NJ_ROOT') or _os.path.abspath(_os.path.join(_os.path.dirname(_os.path.abspath(__file__)), '../..'))
"""Step 4: clean + pack -> assets_v12/texts/occasions_desc.sqlite (+ coverage report)
 Text: MediaWiki TextExtracts plain text (refs, templates, infoboxes, tables, images already removed by the API).
 Cleaning (no rewording): Arabic ي/ك -> Persian ی/ک, ZWNJ kept, stray bidi marks removed, whitespace collapsed,
 trailing reference/navigation sections dropped (پانویس، منابع، ...), empty sections dropped.
 Storage: one row per article; 'lead' plain text (for the summary line, searchable), 'body' = raw DEFLATE (java.util.zip.Inflater(true))
 of the whole cleaned text in a tiny markup: lines starting with '\u0001<level>' are headings, others are paragraphs."""
import json, os, re, sqlite3, zlib, time, sys, hashlib
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from mw import get
HERE = os.path.dirname(os.path.abspath(__file__))
N = NJ_ROOT
OUT = os.environ.get('OUT', N + '/assets_v12/texts/occasions_desc.sqlite')
A = json.load(open(HERE + '/articles.json', encoding='utf-8'))
TM = json.load(open(HERE + '/title_map.json', encoding='utf-8'))
M = json.load(open(HERE + '/matches.json', encoding='utf-8'))
WS_LICENSE = json.load(open(HERE + '/wikishia_license.json', encoding='utf-8'))

DROP = re.compile(r'^(پانویس|پانوشت|پانویس‌ها|منابع|منبع|یادداشت|یادداشت‌ها|جستارهای وابسته|پیوند به بیرون|پیوند به بیرون|پیوندهای بیرونی|'
                  r'مطالعه بیشتر|برای مطالعه بیشتر|کتاب‌شناسی|کتابشناسی|منابع و مآخذ|مآخذ|گالری|نگارخانه|تصاویر|مقالات مرتبط|مقاله‌های مرتبط|'
                  r'وابسته‌ها|پیوندها|ارجاعات|منابع برای مطالعه بیشتر|فهرست منابع|منابع پیشنهادی|گالری تصاویر|نگارخانه تصاویر|مطالعه بیشتر و منابع)$')

def norm(s):
    s = s.replace('ي', 'ی').replace('ى', 'ی').replace('ك', 'ک').replace('\u200e', '').replace('\u200f', '').replace('\u202a', '').replace('\u202b', '').replace('\u202c', '')
    s = s.replace('\u200c\u200c', '\u200c').replace('\u00a0', ' ').replace('\u200b', '')
    s = re.sub(r'[ \t]+', ' ', s)
    return s

_secs = {}
def sections(site, title):
    if (site, title) not in _secs:
        d = get(site, dict(action='parse', page=title, prop='sections', redirects=1))
        _secs[(site, title)] = sorted({norm(re.sub('<[^>]+>', '', x['line'])).strip() for x in d.get('parse', {}).get('sections', [])}, key=len, reverse=True)
    return _secs[(site, title)]

def split_long_headings(ext, site, title):
    """A few WikiShia/Wikipedia pages render a section heading joined with its first paragraph (heading markup inside a template);
    split it back using the page's own section list (action=parse&prop=sections)."""
    out = []
    for line in ext.split('\n'):
        m = re.match(r'^(=+)\s*(.*?)\s*=+$', line.strip())
        if m and len(m.group(2)) > 90:
            h = norm(m.group(2))
            t = next((t for t in sections(site, title) if t and h.startswith(t)), None)
            if t:
                out.append('%s %s %s' % (m.group(1), t, m.group(1))); out.append(h[len(t):].strip()); continue
        out.append(line)
    return '\n'.join(out)

def clean(ext):
    """-> list of (level, heading) / (0, paragraph) items"""
    items = []
    skip_level = None
    for line in ext.split('\n'):
        line = norm(line).strip()
        if not line: continue
        m = re.match(r'^(=+)\s*(.*?)\s*=+$', line)
        if m:
            lvl = len(m.group(1)) - 1  # == x == -> 1
            h = m.group(2)
            if skip_level is not None and lvl > skip_level: continue
            skip_level = None
            if DROP.match(h):
                skip_level = lvl; continue
            items.append((lvl, h)); continue
        if skip_level is not None: continue
        if re.fullmatch(r'[\W\d_]+', line): continue   # lone punctuation / numbers left from removed templates
        items.append((0, line))
    # drop headings with no content under them
    out = []
    for i, (lvl, t) in enumerate(items):
        if lvl:
            nxt = next((x for x in items[i + 1:]), None)
            if nxt is None or (nxt[0] and nxt[0] <= lvl): continue
        out.append((lvl, t))
    return out

def u16(s):
    return len(s.encode('utf-16-le')) // 2   # Java/Kotlin String.length units

def pack(items):
    return '\n'.join(('\u0001%d%s' % (l, t)) if l else t for l, t in items)

if os.path.exists(OUT): os.remove(OUT)
db = sqlite3.connect(OUT)
db.executescript('''
PRAGMA page_size=4096;
CREATE TABLE meta(k TEXT PRIMARY KEY, v TEXT);
CREATE TABLE source(id INTEGER PRIMARY KEY, code TEXT, name TEXT, license TEXT, license_url TEXT, attribution_template TEXT, notice TEXT);
CREATE TABLE article(id INTEGER PRIMARY KEY, source INTEGER, title TEXT, url TEXT, pageid INTEGER, revid INTEGER, rev_ts TEXT, retrieved TEXT,
  wikidata TEXT, history_url TEXT, lead_chars INTEGER, body BLOB, body_chars INTEGER, n_sections INTEGER, sha1 TEXT);
CREATE TABLE dict(id INTEGER PRIMARY KEY, data BLOB);
CREATE TABLE occasion(oid TEXT PRIMARY KEY, event_id INTEGER, src TEXT, calendar TEXT, month INTEGER, day INTEGER, rule TEXT, title TEXT, status TEXT);
CREATE TABLE occasion_article(oid TEXT, article INTEGER, ord INTEGER, role TEXT, how TEXT, PRIMARY KEY(oid, article));
CREATE INDEX oa_article ON occasion_article(article);
CREATE INDEX occ_event ON occasion(event_id);
''')
today = time.strftime('%Y-%m-%d')
db.execute('INSERT INTO source VALUES(1,?,?,?,?,?,?)', ('wp', 'ویکی‌پدیا، دانشنامهٔ آزاد (fa.wikipedia.org)', 'CC BY-SA 4.0',
           'https://creativecommons.org/licenses/by-sa/4.0/deed.fa',
           'از ویکی‌پدیا، دانشنامهٔ آزاد — «{title}» ({url})، نسخهٔ {revid}، با مجوز CC BY-SA 4.0. فهرست نویسندگان: {history_url}',
           'Text is from Persian Wikipedia, licensed CC BY-SA 4.0. Converted to plain text (references, templates, tables and images removed); otherwise unchanged. Any redistribution of this text must keep this attribution and the same license.'))
db.execute('INSERT INTO source VALUES(2,?,?,?,?,?,?)', ('ws', 'ویکی‌شیعه (fa.wikishia.net)', WS_LICENSE['license'], WS_LICENSE['url'],
           'از ویکی‌شیعه — «{title}» ({url})، نسخهٔ {revid}. انتشار با ذکر منبع، طبق «ویکی‌شیعه:حق تکثیر».', WS_LICENSE['notice']))
# shared preset dictionary for DEFLATE (most frequent word trigrams of the corpus, <= 32 KiB), stored in table dict(id=1)
import collections
_all = []
for key, v in sorted(A.items()):
    if 'extract' in v:
        _all.append(pack(clean(split_long_headings(v['extract'], v['site'], v['title']))))
_cnt = collections.Counter()
for t in _all:
    w = t.split()
    for i in range(len(w) - 2): _cnt[' '.join(w[i:i + 3])] += 1
_d = ''
for p, c in _cnt.most_common(8000):
    if len(_d.encode()) > 32000: break
    _d = p + ' ' + _d
DICT = _d.encode()[-32768:]
db.execute('INSERT INTO dict VALUES(1,?)', (DICT,))
aid = {}
stats = {'raw_chars': 0, 'body_bytes': 0, 'lead_bytes': 0}
for key, v in sorted(A.items()):
    if 'extract' not in v: continue
    items = clean(split_long_headings(v['extract'], v['site'], v['title']))
    if not items: continue
    lead = []
    for l, t in items:
        if l: break
        lead.append(t)
    txt = pack(items)
    co = zlib.compressobj(9, zlib.DEFLATED, -15, 9, zdict=DICT)
    body = co.compress(txt.encode('utf-8')) + co.flush()
    lead_s = '\n'.join(lead)
    cur = db.execute('INSERT INTO article(source,title,url,pageid,revid,rev_ts,retrieved,wikidata,history_url,lead_chars,body,body_chars,n_sections,sha1) '
                     'VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?)',
                     (1 if v['site'] == 'wp' else 2, v['title'], v['url'], v['pageid'], v['revid'], v.get('rev_ts'), today, v.get('wikidata'),
                      v['url'].split('/wiki/')[0] + '/w/index.php?curid=%d&action=history' % v['pageid'] if v['site'] == 'wp'
                      else 'https://fa.wikishia.net/w/index.php?curid=%d&action=history' % v['pageid'],
                      u16(lead_s), body, u16(txt), sum(1 for l, _ in items if l), hashlib.sha1(txt.encode()).hexdigest()))
    aid[key] = cur.lastrowid
    stats['raw_chars'] += len(txt); stats['body_bytes'] += len(body); stats['lead_bytes'] += len(lead_s.encode())
    assert zlib.decompressobj(-15, zdict=DICT).decompress(body).decode() == txt

cov = {'total': 0, 'wp': 0, 'ws': 0, 'both': 0, 'none': []}
ROLE_ORD = {'occasion': 0, 'subject': 1, 'day': 2}
HUMAN = json.load(open(HERE + '/wd_human.json'))
EVENT = re.compile(r'^(روز|جشن|عید|شب|هفته|دهه|واقعه|رویداد|نبرد|جنگ|غزوه|عملیات|قیام|نهضت|انقلاب|کودتا|فاجعه|زیارت|مراسم|آیین|آزادسازی|فتح|'
                   r'بمب‌گذاری|انفجار|کشتار|حمله|سقوط|ترور|تظاهرات|زمین‌لرزه|بمباران|اشغال|قتل|آتش‌سوزی|فروریختن|سانحه|حادثه|پرواز|تسخیر|'
                   r'گروگان‌گیری|اعدام|تخریب|هجرت|شهادت|رحلت|ولادت|میلاد|ازدواج|صلح|تولد|مرگ|ولیعهدی|ولایتعهدی|خروج|اسیران|سوگواری|پیاده‌روی)')
def role_fix(role, art):
    if role == 'day': return role
    if HUMAN.get(art.get('wikidata') or ''): return 'subject'
    if EVENT.match(art['title']): return 'occasion'
    return role
for o in M:
    links = []
    for s in ('ws', 'wp'):
        for p in o['pick'][s]:
            ck = TM.get('%s|%s' % (s, p['title']))
            if ck and ck in aid and all(l[0] != aid[ck] for l in links):
                links.append((aid[ck], role_fix(p['role'], A[ck]), p['conf'], s))
    # religious: WikiShia first; others: Wikipedia first. Within a site: occasion, subject, day
    rel = o['type'] == 'religious' or o['calendar'] == 'hijri'
    links.sort(key=lambda l: ((l[3] != 'ws') if rel else (l[3] != 'wp'), l[1] == 'day', l[2] not in ('link', 'curated', 'manual'), ROLE_ORD[l[1]]))
    has = {l[3] for l in links if l[1] != 'day'}
    status = 'ok' if has else ('day_only' if links else 'missing')
    db.execute('INSERT INTO occasion VALUES(?,?,?,?,?,?,?,?,?)', (o['oid'], o['event_id'], o['src'], o['calendar'], o['month'], o['day'], o['rule'], o['title'], status))
    for i, (a, role, conf, s) in enumerate(links):
        db.execute('INSERT INTO occasion_article VALUES(?,?,?,?,?)', (o['oid'], a, i, role, conf))
    cov['total'] += 1
    if 'wp' in has: cov['wp'] += 1
    if 'ws' in has: cov['ws'] += 1
    if has == {'wp', 'ws'}: cov['both'] += 1
    if not has: cov['none'].append((o['oid'], o['title'], status))
meta = {
    'format': 'nojum-occdesc/1', 'built': today,
    'events_file': 'assets/cal/events.json meta.version %s + assets/cal/shia_occ.tsv (WS rows)' % json.load(open(N + '/assets/cal/events.json'))['meta']['version'],
    'body_codec': 'raw DEFLATE (zlib wbits -15, level 9) with preset dictionary dict.data (id=1) of UTF-8 text; java.util.zip.Inflater(true); inf.setDictionary(dict) BEFORE the first inflate(); lead = first lead_chars chars of the decoded text',
    'body_markup': 'lines; a line starting with U+0001 then one digit L is a heading of level L (1=section, 2=subsection...); other lines are paragraphs/list items',
    'text_policy': 'verbatim source text, plain-text conversion by the MediaWiki TextExtracts API; only character normalization (ي/ك->ی/ک), whitespace, and removal of reference/navigation sections. No AI-written content.',
    'order_policy': 'occasion_article.ord: Shia/Hijri occasions WikiShia first, others Wikipedia first; then hand-curated/events.json-linked before search-matched; then role occasion < subject; WikiShia day pages last within their site',
    'char_units': 'lead_chars/body_chars are UTF-16 code units (Kotlin String.length)',
    'coverage': json.dumps({k: (len(v) if isinstance(v, list) else v) for k, v in cov.items()}),
}
db.executemany('INSERT INTO meta VALUES(?,?)', meta.items())
db.commit(); db.execute('VACUUM'); db.close()
json.dump(cov, open(HERE + '/coverage.json', 'w', encoding='utf-8'), ensure_ascii=False, indent=1)
print('articles', len(aid), 'raw chars', stats['raw_chars'], 'deflated body bytes', stats['body_bytes'], 'lead bytes', stats['lead_bytes'])
print('db size', os.path.getsize(OUT))
print('coverage', {k: (len(v) if isinstance(v, list) else v) for k, v in cov.items()})
