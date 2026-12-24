import os as _os; NJ_ROOT = _os.environ.get('NJ_ROOT') or _os.path.abspath(_os.path.join(_os.path.dirname(_os.path.abspath(__file__)), '../../..'))
"""Compare Nojum's Moon-in-Scorpio (tropical sign) ingress/egress times with JPL Horizons.
For each of 50 ingresses (and their egresses) 1395–1410 SH from test/astro/out/ingress_1395_1410.tsv, Horizons gives the Moon's
apparent geocentric ecliptic longitude of date (QUANTITIES 31, ObsEcLon, centre 500@399) at t-120 s, t, t+120 s (UT); the
crossing of 210° / 240° is found by quadratic interpolation and compared with Nojum's time. Output: test/astro/out/horizons_scorpio.txt"""
import urllib.request, urllib.parse, json, re, sys, time
L = [tuple(map(int, l.split())) for l in open(NJ_ROOT + '/test/astro/out/ingress_1395_1410.tsv') if l.strip()]
step = max(1, len(L) // 50)
sel = L[::step][:50]
def jd(ms): return ms / 86400000.0 + 2440587.5
pts = []
for a, b in sel:
    for t, target in ((a, 210.0), (b, 240.0)):
        pts.append((t, target))
def query(times):
    q = {'format': 'json', 'COMMAND': "'301'", 'MAKE_EPHEM': 'YES', 'EPHEM_TYPE': 'OBSERVER', 'CENTER': "'500@399'",
         'TLIST': "'" + ' '.join('%.9f' % x for x in times) + "'", 'TLIST_TYPE': 'JD', 'TIME_TYPE': 'UT', 'QUANTITIES': "'31'",
         'ANG_FORMAT': 'DEG', 'CSV_FORMAT': 'YES', 'EXTRA_PREC': 'YES'}
    u = 'https://ssd.jpl.nasa.gov/api/horizons.api?' + urllib.parse.urlencode(q)
    r = json.load(urllib.request.urlopen(u, timeout=120))['result']
    s = r[r.index('$$SOE') + 5:r.index('$$EOE')]
    vals = []
    for line in s.strip().splitlines():
        f = [x.strip() for x in line.split(',')]
        nums = [x for x in f[1:] if re.match(r'^-?[0-9.]+$', x)]
        vals.append(float(nums[0]))
    return vals
res = []
for i in range(0, len(pts), 20):
    chunk = pts[i:i + 20]
    times = []
    for t, _ in chunk: times += [jd(t - 120000), jd(t), jd(t + 120000)]
    v = query(times)
    for k, (t, target) in enumerate(chunk):
        y0, y1, y2 = v[3 * k:3 * k + 3]
        # unwrap and solve y(x)=target, x in units of 120 s, quadratic through (-1,y0),(0,y1),(1,y2)
        fix = lambda y: y - 360 if y - target > 180 else (y + 360 if target - y > 180 else y)
        y0, y1, y2 = fix(y0), fix(y1), fix(y2)
        A = (y0 + y2) / 2 - y1; B = (y2 - y0) / 2; C = y1 - target
        x = -C / B
        for _ in range(5): x -= (A * x * x + B * x + C) / (2 * A * x + B)
        res.append((t, target, x * 120.0))
    time.sleep(1)
with open(NJ_ROOT + '/test/astro/out/horizons_scorpio.txt', 'w') as w:
    w.write('# Nojum Moon-in-Scorpio edges vs JPL Horizons (DE441, apparent ecliptic of date). dt = Horizons - Nojum, seconds\n')
    for t, target, d in res:
        w.write('%s\t%s\t%+.2f\n' % (time.strftime('%Y-%m-%d %H:%M:%S', time.gmtime(t / 1000)), 'ingress 210' if target == 210 else 'egress 240', d))
    ad = [abs(d) for _, _, d in res]
    w.write('# edges %d  max |dt| %.2f s  mean |dt| %.2f s\n' % (len(ad), max(ad), sum(ad) / len(ad)))
print('edges', len(res), 'max |dt| %.2f s mean %.2f s' % (max(abs(d) for *_, d in res), sum(abs(d) for *_, d in res) / len(res)))
