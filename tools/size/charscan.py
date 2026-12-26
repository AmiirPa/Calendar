# v13.1.7: notes formerly in tools/size/README.md (no .md files in the repo) — kept here verbatim:
# # v13.1.6 size tools
#
# - `apk_zopfli.py` (in `tools/`): re-deflates the APK's compressed entries with Zopfli (standard DEFLATE; every reader unchanged), and
#   deflates `assets/v12/ne_geo.bin`. Called by `build.sh pkg` before zipalign. Needs `pip install zopfli` (copies through without it).
# - `charscan.py`: every character the app can show (sources, text assets, SQLite text and dictionary-deflated bodies, binary string runs).
# - `res/font/nj_naskh_r.ttf` (Scheherazade New) was subset with pyftsubset to: the scanned characters ∪ Basic Latin, Latin-1, Latin
#   Extended-A/B, Arabic (U+0600–06FF, incl. harakat and Quranic marks), General Punctuation (spaces, ZWNJ/ZWJ, bidi controls),
#   Arabic Presentation Forms A/B, variation selectors, U+25CC/U+25CA; all OpenType layout features kept. Dropped: Arabic Extended-A/B
#   (U+0870–08FF, African/Quranic-annotation letters no text uses), Arabic Mathematical Alphabetic Symbols, a few unused symbols, and
#   the Graphite `Silt` / `JSTF` tables (not used by Android). 331 504 → 275 068 bytes.
# - `texq.py`: re-encodes a texture at the lowest WebP quality whose SSIM (luma) vs the shipped file is ≥ the threshold (0.98).
#   Applied in 13.1.6 to earth_day, earth_clouds, earth_labels, sun, mars. Not applied to moon / moon_normal (hero object; a normal map's
#   error shows as shading artefacts) nor where the gain was < 30 KB.
# - R8 (`android/r8-rules.pro`): optimisation on, library classes renamed, app classes kept whole by name. Validation recipe: compile the
#   JVM tests against the normal jars, then run R8 with `--classfile` over app jars + tests jar + kotlin-stdlib (libs: JDK, android.jar,
#   sqlite-jdbc) and run `SettingsEffect` and `Shots … layoutfeat` from that single output jar (13.1.6: both PASS).

import os,re,gzip,sqlite3,zlib,glob,collections,json,sys
root='/workspace/work/clean/Calendar-final'
chars=collections.Counter()
def add(s):
    chars.update(s)
for f in glob.glob(root+'/src/**/*.kt',recursive=True): add(open(f,encoding='utf-8').read())
for f in glob.glob(root+'/assets/**/*',recursive=True):
    if os.path.isdir(f): continue
    b=open(f,'rb').read()
    if f.endswith('.gz'): b=gzip.decompress(b)
    if f.endswith('.lzma'):   # v13.1.7: LZMA-stored assets (tools/size/lzma_assets.py)
        sys.path.insert(0,os.path.dirname(os.path.abspath(__file__))); from lzma_assets import unpack; b=unpack(b); f=f[:-5]
    if f.endswith(('.txt','.tsv','.gz','.json','.csv','.md')):
        add(b.decode('utf-8','ignore')); continue
    if f.endswith('.sqlite'):
        c=sqlite3.connect('file:'+f+'?mode=ro',uri=True)
        dic=None
        try: dic=c.execute('select data from dict where id=1').fetchone()[0]
        except Exception: pass
        for (t,) in c.execute("select name from sqlite_master where type='table'"):
            for row in c.execute(f'select * from "{t}"'):
                for v in row:
                    if isinstance(v,str): add(v)
                    elif isinstance(v,bytes):
                        for wb in (-15,15,31):
                            try:
                                d=zlib.decompressobj(wb,zdict=dic) if dic else zlib.decompressobj(wb)
                                add(d.decompress(v).decode('utf-8','ignore')); break
                            except Exception: pass
        continue
    if f.endswith('.bin'):
        # strings embedded in binary: decode utf-8 runs
        add(b.decode('utf-8','ignore'))
json.dump({hex(ord(k)):v for k,v in chars.items()},open('/workspace/work/size/chars.json','w'))
print(len(chars))
