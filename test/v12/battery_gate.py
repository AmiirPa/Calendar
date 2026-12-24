#!/usr/bin/env python3
"""#83 static battery gate (source scan; NOT a device measurement). Exit 0 = PASS.
Fails on: setRepeating/setInexactRepeating, wakelocks, continuous location updates, TIME_TICK receivers, background Timers /
scheduleAtFixedRate, JobScheduler periods < 15 min, Handler loops < 60 s outside an Activity/visible view, an alarm receiver that
runs the full refresh (icon aliases + jobs) on every alarm, sensors without an unregister, occasion scenes not paused when hidden.
Also #82: every alert notification is drawn with the app font (bitmap path) and the source line has a contrast fix."""
import re, os, sys, glob
N = __import__('os').environ.get('NJ_ROOT') or __import__('os').path.abspath(__import__('os').path.join(__import__('os').path.dirname(__file__), '../..')); S = f'{N}/src/main/java/ir/nojum/calendar'; fails = []; info = []  # v12.4: repo-relative (review N13)
src = {p: open(p).read() for p in glob.glob(f'{S}/**/*.kt', recursive=True)}
app = {p: t for p, t in src.items() if '/app/' in p}
def rel(p): return p.replace(S + '/', '')
for p, t in src.items():
    for pat, why in [(r'\.setRepeating\(|\.setInexactRepeating\(', 'repeating alarm'), (r'newWakeLock\(', 'wakelock'),
                     (r'requestLocationUpdates\(', 'continuous location'), (r'ACTION_TIME_TICK', 'TIME_TICK receiver'),
                     (r'scheduleAtFixedRate\(|java\.util\.Timer\(', 'background timer')]:
        for m in re.finditer(pat, t): fails.append(f'{rel(p)}:{t[:m.start()].count(chr(10)) + 1}: {why}')
    for m in re.finditer(r'setPeriodic\((\d[\d_ ]*)(?:L)?\s*\*?\s*([\d_]*)L?', t):
        a = int(m.group(1).replace('_', '').strip() or 0) * int((m.group(2) or '1').replace('_', '') or 1)
        if a < 15 * 60_000: fails.append(f'{rel(p)}: periodic job < 15 min')
for p, t in app.items():
    for m in re.finditer(r'postDelayed\([^,]+,\s*(\d[\d_]*)L?\)', t):
        ms = int(m.group(1).replace('_', ''))
        if ms < 60_000 and 'Activity' not in os.path.basename(p) and 'stopSelf' not in t[m.start() - 200:m.end() + 10] and 'if (resumed)' not in t[m.start() - 40:m.start()] and 'one-shot debounce' not in t[m.end():m.end() + 80]:   # #105 Perf sampler: runs only while MainActivity is resumed (Perf.onResume/onPause)
            fails.append(f'{rel(p)}: postDelayed {ms} ms outside an Activity')
    if 'registerListener(' in t and 'unregisterListener(' not in t: fails.append(f'{rel(p)}: sensor listener never unregistered')
al = open(f'{S}/app/Alerts.kt').read()
rcv = al[al.index('class AlertReceiver'):]
if 'Notifier.refreshAll(ctx)' in rcv[:3000]: fails.append('AlertReceiver runs the full refreshAll on every alarm')
if 'refreshAfterAlert' not in rcv[:3000]: fails.append('AlertReceiver lacks the light refresh')
ma = open(f'{S}/app/MainActivity.kt').read()
# minimal look: the occasion scenes and the backdrop render thread are deleted; if a scene ever returns it must pause in onPause
if 'OccasionFx' in ma and 'OccasionFx.visible = false' not in ma: fails.append('occasion scenes not paused in onPause')
if 'BackdropView' in ma: fails.append('backdrop render thread is back in MainActivity')
if 'ticker.removeCallbacksAndMessages(null)' not in ma: fails.append('1 s UI ticker not removed in onPause')
nt = open(f'{S}/app/NText.kt').read()
if 'fun tagColor' not in nt or 'createFromAsset' not in nt: fails.append('#82 alert font/contrast fix missing')
# report-only facts
info.append('exact alarms: ' + str(sum(t.count('setExactAndAllowWhileIdle(') + t.count('setAlarmClock(') for t in app.values())) + ' call sites (boundary-only: prayer, hour start, midnight, reminders)')
info.append('Chronometer/TextClock used for live seconds: ' + str(any('setChronometer' in t for t in app.values())) + '/' + str(any('setFormat24Hour' in t for t in app.values())))
print(f'BATTERY GATE: failures={len(fails)}'); [print('  FAIL', f) for f in fails]; [print('  info', i) for i in info]
sys.exit(1 if fails else 0)
