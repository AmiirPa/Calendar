#!/usr/bin/env python3
import os as _os; NJ_ROOT = _os.environ.get('NJ_ROOT') or _os.path.abspath(_os.path.join(_os.path.dirname(_os.path.abspath(__file__)), '..'))
"""Builds docs/REQUESTS_KEYWORD_v12.tsv: every request paragraph/bullet from BRIEF.md, V6_REQUEST.md, V7_REQUEST_RAW.md,
V8_REQUEST_RAW.md, V9_REQUESTS.md, V12_BUGS.md. v12 status is assigned only where v12 work has evidence (keyword rules
below, each pointing to a file); everything else is marked NOT-AUDITED (honest: not re-verified in v12)."""
import re, os
N=NJ_ROOT
SRC=['BRIEF.md','V6_REQUEST.md','V7_REQUEST_RAW.md','V8_REQUEST_RAW.md','V9_REQUESTS.md','V12_BUGS.md']
RULES=[ # (regex, status, evidence)
 (r'دایره|filled circle|status.?bar|نوار وضعیت|small icon|status icon', 'TOPIC ADDRESSED in v12 (keyword match, item not individually verified)', 'app/StatusBmp.kt; v12shots/status_icons.png'),
 (r'اعلان|notification|notif', 'TOPIC ADDRESSED in v12 (keyword match, item not individually verified)', 'app/NText.kt, res/layout/n12_*; v12shots/notif/std_*.png'),
 (r'روشن|light|سفید', 'TOPIC ADDRESSED in v12 (keyword match, item not individually verified)', 'gfx/ui/Theme.kt isLight, Starfield.kt astral-light'),
 (r'تمیز|مینیمال|minimal', 'TOPIC ADDRESSED in v12 (keyword match, item not individually verified)', 'Screens.kt (rename + audit 0 missing tiles)'),
 (r'کهکشان|galaxy|NOAA', 'TOPIC ADDRESSED in v12 (keyword match, item not individually verified)', 'FeatureIndex.kt, Screens.kt'),
 (r'اذان|adhan|یادآور|reminder|alarm', 'PARTIAL in v12 (keyword match)', 'app/Alerts.kt setAlarmClock + quick post; app/Diag.kt; feat9/Pages12.kt DiagPage; gfx/ui/AdhanArt.kt'),
 (r'تقویم هادی|ماهانه|هفتگی|روزانه|holiday ribbon|تعطیل', 'TOPIC ADDRESSED in v12 (keyword match, item not individually verified)', 'gfx/ui/CleanHome.kt; v12shots/home_*.png'),
 (r'حوت|احدب|ممتزج|plain|اصطلاح', 'TOPIC ADDRESSED in v12 (keyword match, item not individually verified)', 'gfx/data/Terms.kt; feat/PKnow.kt glossary toggle'),
 (r'ویجت|widget', 'PARTIAL in v12 (keyword match)', 'WidgetsV9.day responsive; legacy previews still launcher icon'),
 (r'گرگ', 'NOT DONE in v12', ''),
 (r'اسطرلاب|astrolabe', 'NOT DONE in v12', ''),
 (r'افلاک|planetarium', 'NOT DONE in v12', ''),
 (r'ساعت شنی|hourglass|مانده', 'NOT DONE in v12', ''),
]
rows=[]; n=0
for f in SRC:
    txt=open(os.path.join(N,f),encoding='utf-8').read()
    parts=[p.strip() for p in re.split(r'\n\s*\n|\n(?=\s*(?:\d+\.|-|\|)\s)', txt) if p.strip()]
    for p in parts:
        one=re.sub(r'\s+',' ',p)
        if len(one)<12 or one.startswith('#') and len(one)<60 or one.startswith('|---'): continue
        st,ev='NOT-AUDITED in v12',''
        if f=='V12_BUGS.md' or f=='V9_REQUESTS.md' or f=='V8_REQUEST_RAW.md' or f=='V7_REQUEST_RAW.md':
            for rx,s,e in RULES:
                if re.search(rx,one,re.I): st,ev=s,e; break
        n+=1; rows.append((f'R{n:04d}',f,one[:400].replace('\t',' '),st,ev))
with open(os.path.join(N,'docs/REQUESTS_KEYWORD_v12.tsv'),'w',encoding='utf-8') as o:
    o.write('id\tsource\trequest (verbatim, first 400 chars)\tv12_status\tevidence\n')
    for r in rows: o.write('\t'.join(r)+'\n')
from collections import Counter
c=Counter(r[3] for r in rows); print(len(rows),'items'); [print(' ',k,v) for k,v in c.most_common()]
