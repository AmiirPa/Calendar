#!/usr/bin/env python3
"""Quran integrity test (fails with exit 1):
 1. 6,236 ayat, 114 suras, per-sura counts == meta.tsv == canonical Tanzil counts.
 2. Shipped text == official Tanzil Uthmani 1.1 (downloaded 2026-11-19, test/fixtures/) letter-for-letter,
    the only allowed difference being U+0640 tatweel (Tanzil's own 'tatweel' download option).
 3. Each of the 3 Persian translations + the plain Arabic search text has exactly 6,236 lines, none empty.
 4. SHA-256 of the normalised text is pinned."""
import hashlib, sys
N = __import__('os').environ.get('NJ_ROOT') or __import__('os').path.abspath(__import__('os').path.join(__import__('os').path.dirname(__file__), '../..'))  # v12.4: repo-relative (review N13)
sys.path.insert(0, N+'/tools/size'); from lzma_assets import read_asset   # v13.1.7: the texts are stored as .lzma in assets/
def txt(p): return read_asset('/', p).decode('utf-8') if not __import__('os').path.exists(p) else open(p,encoding='utf-8').read()
def body(p): return [l for l in txt(p).split('\n') if l and not l.startswith('#')]
ok=True
def chk(c,msg):
    global ok; print(('PASS ' if c else 'FAIL ')+msg); ok&=c
a=body(N+'/assets/quran/quran-uthmani.txt'); off=body(N+'/test/fixtures/tanzil_uthmani_official_2026-11-19.txt')
chk(len(a)==6236, f'ayat count {len(a)} == 6236')
cnt={}
for l in a: s=int(l.split('|')[0]); cnt[s]=cnt.get(s,0)+1
chk(len(cnt)==114, f'suras {len(cnt)} == 114')
meta=[l.split('\t') for l in open(N+'/assets/quran/meta.tsv',encoding='utf-8').read().split('\n') if l.strip()]
chk({int(m[0]):int(m[1]) for m in meta}==cnt, 'per-sura counts == meta.tsv')
offc={}
for l in off: s=int(l.split('|')[0]); offc[s]=offc.get(s,0)+1
chk(cnt==offc, 'per-sura ayat counts == official Tanzil')
n=lambda s:s.replace('\u0640','')
d=[i for i,(x,y) in enumerate(zip(a,off)) if n(x)!=n(y)]
chk(not d and len(a)==len(off), f'text == official Tanzil (tatweel-normalised); differing ayat: {len(d)}')
h=hashlib.sha256('\n'.join(n(x) for x in a).encode()).hexdigest()
PIN='2e967699a45c23dcd0beeb1ecf8910105dd83ca57b178906b428a942df4b408d'
chk(h==PIN, f'sha256 {h[:16]}… pinned')
for f in ['ar.txt','fa_ansarian.txt','fa_fooladvand.txt','fa_makarem.txt','fa_ghomshei.txt']:
    L=txt(N+'/assets/quran/'+f).split('\n')
    L=L[:6236] if len(L)>6236 and not any(L[6236:]) else L
    chk(len(L)==6236 and all(x.strip() for x in L), f'{f}: {len(L)} lines, none empty')
sys.exit(0 if ok else 1)
