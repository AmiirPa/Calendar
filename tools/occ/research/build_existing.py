import json,gzip,re,sqlite3,csv
import os
HERE=os.path.dirname(os.path.abspath(__file__)); ROOT=os.path.dirname(os.path.dirname(os.path.dirname(HERE)))
EXIST=os.environ.get("NJ_OCC_EXISTING","/tmp/nj_occ_existing.tsv")
A=ROOT+'/assets/'
rows=[]
d=json.load(open(A+'cal/events.json'))
cm={'solar':'jalali','hijri':'hijri','gregorian':'gregorian'}
for e in d['events']:
    if e['calendar'] in cm and e.get('month'): rows.append((cm[e['calendar']],e['month'],e.get('day',0),e['title'],'events.json'))
for l in open(A+'cal/shia_occ.tsv'):
    if l.startswith('#'):continue
    p=l.rstrip('\n').split('\t'); rows.append(('hijri',int(p[0]),int(p[1]),p[4],'shia_occ'))
for l in open(A+'cal/occ_added.tsv'):
    if l.startswith('#'):continue
    p=l.rstrip('\n').split('\t'); rows.append((p[1],int(p[2]),int(p[3]),p[4],'occ_added'))
for e in json.load(open(A+'feat/feat_events_ir_extra.json'))['events']:
    rows.append((cm[e['calendar']],e['month'],e['day'],e['title'],'feat_extra'))
jm={'J':'jalali','H':'hijri','G':'gregorian'}
for l in open(A+'feat/v6events.tsv'):
    if l.startswith('#'):continue
    p=l.rstrip('\n').split('\t'); rows.append((jm[p[1]],int(p[2]),int(p[3]),p[4],'v6'))
tm={'0':'jalali','1':'hijri','2':'gregorian'}
import sys,os; sys.path.insert(0,os.path.join(os.path.dirname(os.path.abspath(__file__)),'..','..','size')); from lzma_assets import read_asset   # v13.1.7: .lzma
for l in read_asset(A,'v121/occ_extra.tsv').decode('utf-8').splitlines(True):
    if l.startswith('#'):continue
    p=l.rstrip('\n').split('\t')
    rows.append((tm[p[1]],int(p[3]),int(p[4]),p[8],'occ_extra'))
con=sqlite3.connect(A+'v12db/occasions_desc.sqlite')
for cal,m,dd,t in con.execute('select calendar,month,day,title from occasion'):
    if m: rows.append((cm.get(cal,cal),m,dd or 0,t,'occ_desc'))
with open(EXIST,'w') as f:
    for r in rows: f.write('\t'.join(map(str,r))+'\n')
print(len(rows))
