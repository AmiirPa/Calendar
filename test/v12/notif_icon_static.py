#!/usr/bin/env python3
import os as _os; NJ_ROOT = _os.environ.get('NJ_ROOT') or _os.path.abspath(_os.path.join(_os.path.dirname(_os.path.abspath(__file__)), '../..'))
"""#104 gate (static half of notif_font_gate): exactly one notification may carry the day-number small icon.

For each scenario (boot, unlock, app open, settings change, alert fire) the entry points that post notifications are listed below.
Every `.setSmallIcon(...)` in those functions is classified as a DAY-NUMBER icon (dayIcon / StatusBmp.icon / StatusItems.mainIcon /
StatusItems.icon of the main kind) or not, together with the notification id its builder is posted under. The scenario fails when
  * a day-number icon is posted under any id other than Notifier.ID_TODAY  (→ two «۲» in the status bar), or
  * date notifications (channel CH_TODAY) are posted under more than one id  (boot/first-second/direct-boot must REPLACE the main one), or
  * status-bar extra items can include the main item's kind (duplicate of the date icon).
Usage: notif_icon_static.py [src_root]   exit 1 on failure.  Fails on 12.0.15 sources (Alerts.postT/summary used Notifier.dayIcon).
"""
import re, sys, os
root = sys.argv[1] if len(sys.argv) > 1 and sys.argv[1] else NJ_ROOT + '/src/main/java/ir/nojum/calendar'
APP = os.path.join(root, 'app')
DAY = re.compile(r'setSmallIcon\((?:Notifier\.)?dayIcon\(|setSmallIcon\(StatusBmp\.icon\(|setSmallIcon\(StatusItems\.mainIcon\(|setSmallIcon\(icon\(ctx, kv, kind')

def funcs(path):
    """Top-level-ish functions (indent <= 4) → body text."""
    out = {}; cur = None; buf = []
    for ln in open(path, encoding='utf-8'):
        m = re.match(r'^(?:class|object) (\w+)|^ {0,4}(?:private |internal |override )*fun (\w+)', ln)
        if m:
            if cur: out[cur] = ''.join(buf)
            if m.group(1): owner = m.group(1); cur = None; buf = []; funcs.owner = owner; continue
            cur = f'{funcs.owner}.{m.group(2)}'; buf = [ln]
        elif cur: buf.append(ln)
    if cur: out[cur] = ''.join(buf)
    return out
funcs.owner = ''

F = {}
for fn in ['Notify.kt', 'Notif13A.kt', 'Alerts.kt', 'V6Android.kt', 'StatusItems.kt']:
    p = os.path.join(APP, fn)
    if os.path.exists(p): F.update({k: (fn, v) for k, v in funcs(p).items()})

def post_ids(name, body):
    """Ids a function posts its builders under (DateService.quick is returned into startForeground(ID_TODAY))."""
    ids = set(re.findall(r'(?:notify|notifyStable)\(\s*(?:ctx,\s*)?([\w.\[\]]+)', body))
    ids |= set(re.findall(r'startForeground\(([\w.]+)', body))
    if name == 'DateService.quick':
        svc = F.get('DateService.onStartCommand', ('', ''))[1]
        if 'latest ?: quick()' in svc: ids |= set(re.findall(r'startForeground\(([\w.]+)', svc))
    if name == 'Notif13A.build':   # build() returns the notification; post() hands it to notifyStable(ID_TODAY) and DateService.latest
        ids |= set(re.findall(r'notifyStable\(ctx, ([\w.]+)', F.get('Notif13A.post', ('', ''))[1]))
    return {i.replace('Notifier.', '') for i in ids if i not in ('n', 'b')}

SCEN = {
    'boot':            ['Notifier.directBoot', 'DateService.quick', 'Notif13A.build', 'StatusItems.post'],
    'unlock':          ['DateService.quick', 'Notif13A.build', 'Notifier.showToday', 'StatusItems.post', 'Notif6.showAll'],
    'app open':        ['Notif13A.build', 'Notifier.showToday', 'StatusItems.post', 'Notif6.showAll'],
    'settings change': ['Notif13A.build', 'Notifier.showToday', 'StatusItems.post', 'Notif6.showAll'],
    'alert fire':      ['Notif13A.build', 'StatusItems.post', 'Alerts.postT', 'Alerts.summary', 'Notif6.showAll'],
}
fails = []; checks = 0
# legacy showToday is split over helpers in Notify.kt — every Notifier function using CH_TODAY counts as a date poster
date_fns = [k for k, (f, b) in F.items() if 'CH_TODAY)' in b or 'CH_TODAY,' in b]
for sc, names in SCEN.items():
    names = set(names) | (set(date_fns) if sc != 'alert fire' else set(names))
    day_posts = set(); date_ids = set()
    for nm in sorted(names):
        if nm not in F: continue
        fn, body = F[nm]; ids = post_ids(nm, body)
        for ln in body.splitlines():
            if '.setSmallIcon(' not in ln: continue
            checks += 1
            if not DAY.search(ln): continue
            if nm == 'StatusItems.post':
                if 'en.drop(1)' not in body: fails.append(f'[{sc}] StatusItems.post: extras may include the main kind (no en.drop(1))')
                continue   # distinct kinds (قمری/میلادی/weekday) on their own ids by design; main kind excluded above
            bad = ids - {'ID_TODAY'}
            if not ids or bad: fails.append(f'[{sc}] {fn}:{nm} posts a DAY-NUMBER small icon under id(s) {sorted(bad) or "?"} (only ID_TODAY may)')
            else: day_posts.add('ID_TODAY')
        if 'CH_TODAY' in body: date_ids |= (ids or {'?'})
    checks += 2
    if len(day_posts) > 1: fails.append(f'[{sc}] {len(day_posts)} notification ids carry a day-number icon: {sorted(day_posts)}')
    if len(date_ids - {'?'}) > 1: fails.append(f'[{sc}] date notifications posted under different ids {sorted(date_ids)}')
# Notifier.appIcon must exist and be a resource icon (monochrome), never a day bitmap
ap = F.get('Notifier.appIcon'); checks += 1
if not ap or 'ic_stat_app' not in ap[1]: fails.append('Notifier.appIcon (monochrome ic_stat_app) missing')
# ---- #108 (b): no system header time on alerts (One UI draws `when` even with showWhen=false → when must be 0)
for fn, pat in [('Alerts.kt', r'fun postT\b'), ('Alerts.kt', r'fun summary\b'), ('V6Android.kt', r'fun post\(id'), ('Extras.kt', r'ic_lock_idle_alarm'), ('V3Android.kt', r'ic_lock_idle_alarm')]:
    src = open(os.path.join(APP, fn), encoding='utf-8').read(); m = re.search(pat, src); checks += 1
    seg = src[m.start(): m.start() + 2500] if m else ''
    if not m or 'setWhen(0L)' not in seg: fails.append(f'#108 {fn} {pat}: alert builder without setWhen(0L) → Latin header time on Samsung')
    elif re.search(r'setShowWhen\(true\)|setUsesChronometer\(true\)', seg): fails.append(f'#108 {fn} {pat}: header time/chronometer enabled')
# ---- #108 (a): long alert text (salawat, ziyarat, duas) is either fully rendered or gets «ادامه…» + a «متن کامل» action
nt = open(os.path.join(APP, 'NText.kt'), encoding='utf-8').read(); checks += 4
ab = nt[nt.find('fun alertBitmap'):]
if re.search(r'for \(l in o\.body\) parts \+= lay\(l, tfR2, 12f, fg, inner, [1-9]\)', ab): fails.append('#108 alert body capped at a few lines (silent «…» truncation)')
if 'lastTruncated = h > maxH' not in ab or 'ادامه…' not in ab: fails.append('#108 alertBitmap has no auto-fit / explicit «ادامه…»')
if 'if (lastTruncated) fullTextAction(' not in nt: fails.append('#108 no «متن کامل» action when the text does not fit')
if '"fullText"' not in open(os.path.join(APP, 'MainActivity.kt'), encoding='utf-8').read(): fails.append('#108 MainActivity does not show the full text')
for f in fails: print('FAIL', f)
print(f'notif_icon_static: {checks} checks, {len(fails)} failures'); sys.exit(1 if fails else 0)
