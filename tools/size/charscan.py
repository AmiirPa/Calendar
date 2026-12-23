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
