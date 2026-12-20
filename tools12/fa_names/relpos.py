#!/usr/bin/env python3
"""Reference implementation of the place-detail «موقعیت» text (#61). The Kotlin port is api/PlaceRelPos.kt; both must give
identical strings for test/places/golden_relpos.tsv.
Definitions
  bearing   initial great-circle bearing (deg from true north) from the reference point to the place.
  dir8      8 sectors of 45° centred on N(0) NE(45) E(90) SE(135) S(180) SW(225) W(270) NW(315):
            شمال، شمال‌شرقی، شرق، جنوب‌شرقی، جنوب، جنوب‌غربی، غرب، شمال‌غربی.
  part-of   (country, province): offset of the place from the unit's polygon centroid in km (east dx, north dy) scaled by the unit's
            half extents (u = dx/half_ew, v = dy/half_ns). |u|<0.15 and |v|<0.15 -> «مرکز» (central band, ~15 % of extent);
            else dir8(atan2(u, v)) — direction within the unit's own shape.
  seat      county seat: «N کیلومتری <dir8> شهر S (مرکز شهرستان)» with N = geodesic distance (<10 km: one decimal), dir8 of the
            bearing seat->place; the seat itself -> «مرکز شهرستان»; < 0.5 km -> «در شهر S».
  neighbours  per 45° sector around the place (bearing place->neighbour): among located settlements (ir.bin kind 0..5, never
            LOCALITY) within 25 km (40 km when the place is a city or larger), pick the minimum of
            (rank gap = max(0, kind - own kind), transliterated name?, distance): same-or-higher rank first, sourced names first,
            then nearest. Sectors with nothing are omitted.
  approximate positions (flag 1): text says «موقعیت تقریبی» and no neighbour list is produced."""
import math, sys, os, csv, collections
HERE = os.path.dirname(os.path.abspath(__file__)); sys.path.insert(0, HERE)
from njpl_rw import Njpl
D8 = ['شمال', 'شمال\u200cشرقی', 'شرق', 'جنوب\u200cشرقی', 'جنوب', 'جنوب\u200cغربی', 'غرب', 'شمال\u200cغربی']
FROM8 = D8
FD = str.maketrans('0123456789.', '۰۱۲۳۴۵۶۷۸۹٫')
def fa(x): return str(x).translate(FD)
R = 6371.0088
def hav(a, b, c, d):
    p1, p2 = math.radians(a), math.radians(c); dp = p2 - p1; dl = math.radians(d - b)
    h = math.sin(dp / 2) ** 2 + math.cos(p1) * math.cos(p2) * math.sin(dl / 2) ** 2
    return 2 * R * math.asin(min(1.0, math.sqrt(h)))
def bearing(a, b, c, d):
    p1, p2 = math.radians(a), math.radians(c); dl = math.radians(d - b)
    return (math.degrees(math.atan2(math.sin(dl) * math.cos(p2), math.cos(p1) * math.sin(p2) - math.sin(p1) * math.cos(p2) * math.cos(dl))) + 360) % 360
def dir8(b): return int(((b + 22.5) % 360) // 45)
def dms(v, pos, neg):
    h = pos if v >= 0 else neg; v = abs(v); d = int(v); m = int((v - d) * 60); s = (v - d - m / 60) * 3600
    if s >= 59.95: s = 0; m += 1
    if m == 60: m = 0; d += 1
    return '%s°%s′%s″ %s' % (fa(d), fa('%02d' % m), fa('%04.1f' % s), h)
def coords(lat, lon):
    return dict(decimal='%s، %s' % (fa('%.5f' % lat), fa('%.5f' % lon)), dms='%s، %s' % (dms(lat, 'شمالی', 'جنوبی'), dms(lon, 'شرقی', 'غربی')))
def km_text(d): return fa('%.1f' % d) if d < 10 else fa(str(int(round(d))))
class Geo:
    def __init__(self, irbin=os.path.join(HERE, 'out/ir.bin'), admgeo=os.path.join(HERE, 'out/ir_admgeo.tsv')):
        self.f = Njpl(irbin); self.rec = {r['id']: r for r in self.f.recs}
        self.a = {}
        for l in open(admgeo, encoding='utf-8'):
            if l.startswith('#') or l.startswith('adm\t'): continue
            c = l.rstrip('\n').split('\t')
            self.a[int(c[0])] = dict(level=int(c[1]), name=c[2], lat=float(c[3]) if c[3] else None, lon=float(c[4]) if c[4] else None,
                                     hx=float(c[5]) if c[5] else None, hy=float(c[6]) if c[6] else None, seat=int(c[7]) if c[7] else None, seatName=c[8])
        self.g = collections.defaultdict(list)
        for r in self.f.recs:
            if not r['flags'] & 1 and r['kind'] <= 5: self.g[(int(r['lat'] / 1e5), int(r['lon'] / 1e5))].append(r)   # 0.1° cells
    def part(self, unit, lat, lon):
        a = self.a.get(unit)
        if not a or a['lat'] is None: return None
        dx = math.radians(lon - a['lon']) * math.cos(math.radians((lat + a['lat']) / 2)) * R; dy = math.radians(lat - a['lat']) * R
        u, v = dx / a['hx'], dy / a['hy']
        if abs(u) < 0.15 and abs(v) < 0.15: return 'مرکز'
        return D8[dir8((math.degrees(math.atan2(u, v)) + 360) % 360)]
    def describe(self, rid):
        r = self.rec[rid]; lat, lon = r['lat'] / 1e6, r['lon'] / 1e6
        out = dict(id=rid, name=r['fa'], approx=bool(r['flags'] & 1), **coords(lat, lon))
        adm = r['adm']; cty = prv = None
        if adm != 0xFFFF:
            if self.f.adm[adm]['lev'] == 2: cty = adm; prv = self.f.adm[adm]['par']
            else: prv = adm
        parts = []
        p = self.part(-1, lat, lon)
        if p: parts.append(('در مرکز ایران' if p == 'مرکز' else 'در %s ایران' % p))
        if prv is not None:
            p = self.part(prv, lat, lon); nm = self.f.adm[prv]['fa']
            if p: parts.append('مرکز استان %s' % nm if p == 'مرکز' else '%s استان %s' % (p, nm))
        else: parts.append('استان نامعلوم')
        if cty is not None:
            a = self.a.get(cty); s = self.rec.get(a['seat']) if a and a['seat'] else None
            if s is None: parts.append('شهرستان %s (مرکز شهرستان نامعلوم)' % self.f.adm[cty]['fa'])
            elif s['id'] == rid: parts.append('مرکز شهرستان %s' % self.f.adm[cty]['fa'])
            else:
                d = hav(s['lat'] / 1e6, s['lon'] / 1e6, lat, lon)
                if d < 0.5: parts.append('در شهر %s' % s['fa'])
                else: parts.append('%s کیلومتری %s شهر %s (مرکز شهرستان %s)' % (km_text(d), D8[dir8(bearing(s['lat'] / 1e6, s['lon'] / 1e6, lat, lon))], s['fa'], self.f.adm[cty]['fa']))
        else: parts.append('شهرستان نامعلوم')
        out['position'] = '،\u200c '.replace('\u200c', '').join(parts)
        if r['flags'] & 1: out['position'] = 'موقعیت تقریبی — ' + out['position']; out['neighbours'] = ''; return out
        best = {}; maxkm = 40 if r['kind'] <= 3 else 25; nc = 5 if maxkm > 25 else 3
        for di in range(-nc, nc + 1):
            for dj in range(-nc, nc + 1):
                for q in self.g.get((int(r['lat'] / 1e5) + di, int(r['lon'] / 1e5) + dj), ()):
                    if q['id'] == rid or q['kind'] > 5: continue
                    d = hav(lat, lon, q['lat'] / 1e6, q['lon'] / 1e6)
                    if d < 0.3 or d > maxkm: continue
                    sec = dir8(bearing(lat, lon, q['lat'] / 1e6, q['lon'] / 1e6))
                    key = (max(0, q['kind'] - r['kind']), 1 if q['flags'] & 2 else 0, d, q['id'])
                    if sec not in best or key < best[sec][0]: best[sec] = (key, q, d)
        nb = []
        for sec in range(8):
            if sec in best: nb.append('از %s با %s (%s کیلومتر)' % (FROM8[sec], best[sec][1]['fa'], km_text(best[sec][2])))
        out['neighbours'] = '، '.join(nb)
        return out
if __name__ == '__main__':
    g = Geo()
    for a in sys.argv[1:]:
        d = g.describe(int(a)); print('\n'.join('%s: %s' % kv for kv in d.items())); print()
