#!/usr/bin/env python3
import os as _os; NJ_ROOT = _os.environ.get('NJ_ROOT') or _os.path.abspath(_os.path.join(_os.path.dirname(_os.path.abspath(__file__)), '../..'))
"""raw/wd_ir_*.tsv + raw/fawiki_lead.jsonl -> work_wd_ir.tsv
cols: qid lat lon gn fa_label fawiki_title wp_official wp_bold wp_local stat_code en_label"""
import glob, re, json, os, sys
os.chdir(os.path.dirname(os.path.abspath(__file__)))
sys.path.insert(0, NJ_ROOT + '/tools/places')
def lit(s):
    m = re.match(r'"(.*)"(@[\w-]+)?$', s); return m.group(1) if m else s.strip('"')
lead = {}; apititle = {}
for l in open('raw/fawiki_lead.jsonl', encoding='utf-8'):
    d = json.loads(l)
    if d['text']: lead[d['q']] = d['text']
    if d.get('title'): apititle[d['q']] = d['title']
FD = str.maketrans('۰۱۲۳۴۵۶۷۸۹٠١٢٣٤٥٦٧٨٩', '01234567890123456789')
def clean(v):
    v = re.sub(r'<ref[^>]*/>|<ref.*?</ref>|<!--.*?-->|<[^>]+>', '', v, flags=re.S)
    v = re.sub(r'\[\[(?:[^|\]]*\|)?([^\]]*)\]\]', r'\1', v)
    v = re.sub(r'\{\{[^}]*\}\}', '', v)
    v = re.sub(r"'{2,}", '', v)
    v = re.split(r'[<\n]|\s[-–]\s|،|,|\(|/|؛| یا ', v)[0]
    return v.strip(' :|')
def param(txt, names):
    for n in names:
        m = re.search(r'\|\s*' + n + r'\s*=\s*([^\n|]*)', txt)
        if m:
            v = clean(m.group(1))
            if v and re.search('[\u0600-\u06ff]', v): return v
    return ''
OFF = [r'نام[\s\u200c_]*رسمی', 'نام']
LOC = [r'نام[\s\u200c_]*(?:محلی|بومی)']
rows = {}
for f in sorted(glob.glob('raw/wd_ir_*.tsv')):
    for l in open(f, encoding='utf-8').read().split('\n')[1:]:
        if not l: continue
        c = l.split('\t'); c += [''] * (7 - len(c))
        q = c[0].rsplit('/', 1)[-1].rstrip('>')
        if q in rows: continue
        fw = lit(c[2]); txt = lead.get(fw, '')
        bold = ''
        body = re.sub(r'\{\{(?:[^{}]|\{\{[^{}]*\}\})*\}\}', '', txt, flags=re.S)
        m = re.search(r"'''(.+?)'''", body)
        if m: bold = clean(m.group(1))
        sc = ''
        m = re.search(r'\|\s*کد[\s\u200c]*آماری\s*=\s*([0-9۰-۹٠-٩]+)', txt)
        if m: sc = m.group(1).translate(FD)
        rows[q] = [q, c[3], c[4], lit(c[5]), lit(c[1]), apititle.get(fw, fw), param(txt, OFF) if txt else '', bold, param(txt, LOC) if txt else '', sc, lit(c[6])]
with open('work_wd_ir.tsv', 'w', encoding='utf-8') as fo:
    fo.write('qid\tlat\tlon\tgn\tfa_label\tfawiki_title\twp_official\twp_bold\twp_local\tstat_code\ten_label\n')
    for r in rows.values(): fo.write('\t'.join(x.replace('\t', ' ') for x in r) + '\n')
print(len(rows), 'with official', sum(1 for r in rows.values() if r[6]), 'bold', sum(1 for r in rows.values() if r[7]), 'code', sum(1 for r in rows.values() if r[9]))
