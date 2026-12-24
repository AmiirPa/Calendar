#!/usr/bin/env python3
import os as _os; NJ_ROOT = _os.environ.get('NJ_ROOT') or _os.path.abspath(_os.path.join(_os.path.dirname(_os.path.abspath(__file__)), '../..'))
"""#103 gate (source half): every notification builder in app/ renders its text through NFont (bitmap text in the selected
font + digit setting), no system-drawn `when`, no IMPORTANCE_MIN alert channel (One UI minimises those to a system-font line).
Usage: notif_font_static.py [src_root]"""
import re, sys, os
S = sys.argv[1] if len(sys.argv) > 1 else NJ_ROOT + '/src/main/java/ir/nojum/calendar'
A = os.path.join(S, 'app'); fails = []
# builder sites that are NOT user-visible text paths, with the reason (kept explicit so a new one cannot slip in)
EXEMPT = {('Notify.kt', 'showToday'): 'legacy fallback (incl. its opt-in n8 chronometer header), runs only if the Notif13 engine throws (Notif13A.post is wrapped in NFont.scope)',
          ('Notify.kt', 'showToday#public'): 'lock-screen public version of the legacy fallback'}
def funcs(src):
    out = []; cur = None
    for i, l in enumerate(src.split('\n')):
        m = re.match(r'\s*(?:override\s+|private\s+|internal\s+)*fun\s+(?:<[^>]+>\s*)?([A-Za-z0-9_]+)', l)
        ind = len(l) - len(l.lstrip())
        if m and (cur is None or ind <= cur[3]): cur = [m.group(1), i, [], ind]; out.append(cur)   # local funs stay in their parent
        if cur: cur[2].append(l)
    return out
for fn in sorted(os.listdir(A)):
    if not fn.endswith('.kt'): continue
    src = open(os.path.join(A, fn)).read()
    for name, line, body, _ in funcs(src):
        b = '\n'.join(body)
        if 'setShowWhen(true)' in b and (fn, name) not in EXEMPT: fails.append(f'{fn}:{line+1} fun {name}: setShowWhen(true) — SystemUI draws the time in the system font/Latin digits')
        n = b.count('Notification.Builder(ctx') + b.count('Notification.Builder(this')
        if n == 0: continue
        if (fn, name) in EXEMPT: continue
        uses = 'NFont.' in b or (fn == 'Notif13A.kt' and name in ('build', 'base') and 'NFont.scope(ctx) { build(' in src) or (fn == 'Alerts.kt' and name == 'summary' and 'NFont.plain' in b)
        if not uses: fails.append(f'{fn}:{line+1} fun {name}: notification builder without NFont (system font / unconverted digits)')
        if fn == 'Alerts.kt' and name == 'postT' and 'NFont.scope(ctx) { NText.alert' not in b: fails.append('Alerts.postT: NText.alert not inside NFont.scope')
nt = open(os.path.join(A, 'Notify.kt')).read()
m = re.search(r'fun alertChannel.*?\n    }\n', nt, re.S)
if m and 'IMPORTANCE_MIN' in m.group(0): fails.append('Notify.alertChannel: IMPORTANCE_MIN channel (One UI minimised one-line system-font notification)')
if 'NFont.scope' not in nt or 'fun art' not in nt: fails.append('Notifier.art does not load the app font / digit setting (NFont.scope)')
n13 = open(os.path.join(S, 'gfx/ui/Notif13.kt')).read()
for f in ('wB', 'wR'):
    m = re.search(r'fun %s\(font: Int\) = when \(font\) \{[^}]*else -> (\d+)' % f, n13)
    if not m or int(m.group(1)) >= 10: fails.append(f'Notif13.{f}(0) is a fixed bundled face ({m.group(1) if m else "?"}) not the app font')
ntx = open(os.path.join(A, 'NText.kt')).read()
if 'NFont.dig(P' not in ntx: fails.append('NText.alert: strings not digit-normalised')
for f in fails: print('FAIL', f)
print(f'notif_font_gate static: {len(fails)} failures'); sys.exit(1 if fails else 0)
