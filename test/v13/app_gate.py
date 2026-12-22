#!/usr/bin/env python3
"""v13.1.4 app-layer gate (review section 1). Static checks, exit 0 = PASS:
 - build: targetSdk/compileSdk 36, warnings not hidden (no -nowarn in kc.sh), every stage fails hard (no «keeping the previous
   good feat.jar», no `|| true` after javac/R8), versionCode from VERSION and never below the newest release tag;
 - manifest: predictive back opted in (enableOnBackInvokedCallback) and every activity that handles back registers BackNav;
   backup rules present and referenced; DATE_CHANGED not on a manifest receiver; QUICKBOOT on its own receiver;
 - notifications: every literal id in app/Alerts.kt is distinct (1-M1);
 - no direct onBackPressed() calls (not delivered on API 36)."""
import os, re, sys, subprocess
N = os.environ.get('NJ_ROOT') or os.path.abspath(os.path.join(os.path.dirname(__file__), '../..'))
A = os.path.join(N, 'src/main/java/ir/nojum/calendar/app')
rd = lambda p: open(os.path.join(N, p), encoding='utf-8').read()
fails = []; ok = 0
def chk(c, m):
    global ok
    if c: ok += 1
    else: fails.append(m)
b = rd('build.sh'); k = rd('kc.sh'); man = rd('android/AndroidManifest.xml')
chk('SDK=36' in b and '--target-sdk-version $SDK' in b, 'build.sh: targetSdk is not 36')
chk('android-$SDK' in b and 'android-36' in k, 'build.sh/kc.sh: not compiled against android-36')
chk(not re.search(r'kotlinc[^\n]*-nowarn', k), 'kc.sh hides warnings (-nowarn)')
chk('keeping the previous good' not in b, 'build.sh: feat failure still falls back to a stale jar')
chk(not re.search(r'javac[^\n]*\|\|\s*true', b), 'build.sh: javac failure ignored')
chk(not re.search(r'R8[^\n]*\n[^\n]*\|\|\s*true\s*$', b, re.M) and 'head -20 || true' not in b, 'build.sh: R8 failure ignored')
chk('set -e -o pipefail' in b and 'set -e -o pipefail' in k, 'build.sh/kc.sh: pipefail missing')
vn, vc = rd('VERSION').split()
chk('read -r VN0 VC0 < $N/VERSION' in b, 'build.sh does not read VERSION')
try:
    tags = subprocess.run(['git', '-C', N, 'tag', '-l', 'v*'], capture_output=True, text=True).stdout.split()
    codes = [int(m.group(1)) * 100 + int(m.group(2)) * 10 + int(m.group(3)) for t in tags for m in [re.match(r'^v(\d+)\.(\d)\.(\d)$', t)] if m]
    chk(not codes or int(vc) >= max(codes), f'VERSION code {vc} below newest release {max(codes) if codes else 0}')
except Exception as e: print('info: no git tags', e)
chk('android:enableOnBackInvokedCallback="true"' in man, 'manifest: predictive back not opted in')
for f, cls in [('MainActivity.kt', 'MainActivity'), ('V3Android.kt', 'AdhanActivity')]:
    chk('BackNav.install(this)' in open(os.path.join(A, f), encoding='utf-8').read(), f'{cls}: no OnBackInvokedCallback')
chk('@xml/data_extraction_rules' in man and '@xml/backup_rules' in man, 'manifest: backup rules not referenced')
for x in ['data_extraction_rules', 'backup_rules']:
    chk(os.path.exists(os.path.join(N, f'res/xml/{x}.xml')) and 'db12/' in rd(f'res/xml/{x}.xml'), f'res/xml/{x}.xml missing or keeps db12/')
chk('ACTION_DATE_CHANGED' not in man and 'action.DATE_CHANGED' not in man, 'manifest: DATE_CHANGED on a manifest receiver (never delivered on 26+)')
rr = re.search(r'\.app\.RestartReceiver".*?</receiver>', man, re.S).group(0)
chk('QUICKBOOT' not in rr and '.app.QuickbootReceiver' in man, 'QUICKBOOT still on RestartReceiver')
al = open(os.path.join(A, 'Alerts.kt'), encoding='utf-8').read()
ids = dict((m.group(1), int(m.group(2))) for m in re.finditer(r'const val (ID_\w+) = (\d+)', al))
dup = {v for v in ids.values() if list(ids.values()).count(v) > 1}
chk(not dup, f'Alerts notification ids collide: {sorted(dup)} {ids}')
chk(not re.search(r'postT\(ctx, ID_PRAYER \+ 1', al), 'pre-adhan still posts as ID_PRAYER + 1 (= ID_PERSONAL)')
nocomment = lambda t: re.sub(r'/\*.*?\*/', '', re.sub(r'//[^\n]*', '', t), flags=re.S)
srcs = ''.join(nocomment(open(os.path.join(dp, f), encoding='utf-8').read()) for dp, _, fs in os.walk(os.path.join(N, 'src')) for f in fs if f.endswith('.kt'))
chk(not re.search(r'(?<!fun )(?<!super\.)\bonBackPressed\(\)', re.sub(r'override fun onBackPressed\(\)', '', srcs)), 'a direct onBackPressed() call remains')
print(f'APP GATE: checks={ok + len(fails)} failures={len(fails)}')
for f in fails: print('  FAIL', f)
sys.exit(1 if fails else 0)
