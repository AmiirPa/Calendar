import os as _os; NJ_ROOT = _os.environ.get('NJ_ROOT') or _os.path.abspath(_os.path.join(_os.path.dirname(_os.path.abspath(__file__)), '..'))
import collections
rows=[];sec=None;n=0
st={'D':'DONE','P':'PARTIAL','M':'MISSING'}
for line in open('rows.txt',encoding='utf8'):
    line=line.rstrip('\n')
    if not line.strip(): continue
    p=line.split('\t')
    if p[0]=='#S': sec=p[1]; continue
    n+=1; feat,s,ev,todo=(p+['','',''])[:4]
    rows.append((f'G{n:03d}',sec,feat,st[s],ev,todo))
with open(NJ_ROOT + '/docs/SPEC_GAP_20261219.tsv','w',encoding='utf8') as f:
    f.write('id\tsection\tfeature\tstatus\tevidence/file\twhat to do\n')
    for r in rows: f.write('\t'.join(r)+'\n')
c=collections.Counter(r[3] for r in rows); print(len(rows),c)
bs=collections.OrderedDict()
for r in rows: bs.setdefault(r[1],collections.Counter())[r[3]]+=1
for k,v in bs.items(): print(f"| {k} | {v['DONE']} | {v['PARTIAL']} | {v['MISSING']} |")
