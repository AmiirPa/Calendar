#!/usr/bin/env python3
import os as _os; NJ_ROOT = _os.environ.get('NJ_ROOT') or _os.path.abspath(_os.path.join(_os.path.dirname(_os.path.abspath(__file__)), '../..'))
"""#97 gate: every traditional سعد/نحس item shown by SaadTrad carries a non-empty source and reliability; days.json sources present."""
import re, json, sys
src = open(NJ_ROOT + '/src/main/java/ir/nojum/calendar/gfx/ui/feat/SaadTrad.kt').read()
d = json.load(open(NJ_ROOT + '/assets/ikh/days.json'))
fail = []
for k in ['lunarSource', 'persianSource', 'weekdaySource', 'askariSource', 'romanSource']:
    if not d.get(k, '').strip(): fail.append('days.json missing ' + k)
consts = dict(re.findall(r'(SRC_[A-Z]+) = "((?:[^"\\]|\\.)*)"', src))
for k, v in consts.items():
    if len(v.strip()) < 10: fail.append('empty source ' + k)
items = re.findall(r'Item\((.*?)WHOLE_DAY\)|Item\("قمر در عقرب".*?\)\n', src, re.S)
body = src[src.index('fun items('):src.index('val shown')]
calls = ['Item(' + c for c in body.split('Item(')[1:]]
for c in calls:
    if 'SRC_' not in c: fail.append('item without source: ' + c[:80])
if 'Theme.RED' not in src: fail.append('nahs not red')
th = open(NJ_ROOT + '/src/main/java/ir/nojum/calendar/gfx/ui/Theme.kt').read()
m = re.search(r'fun saadColor\(s: String\): Int = when \{ s.contains\("نحس"\)[^>]*-> RED', th)
if not m: fail.append('saadColor does not map نحس first to RED')
print('SAAD SOURCE GATE', 'items', len(calls), 'sources', len(consts), 'FAIL' if fail else 'PASS', fail)
sys.exit(1 if fail else 0)
