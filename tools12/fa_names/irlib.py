import os as _os; NJ_ROOT = _os.environ.get('NJ_ROOT') or _os.path.abspath(_os.path.join(_os.path.dirname(_os.path.abspath(__file__)), '../..'))
"""Shared readers for the Persian-name fix (v12.0.13 #55). NJPL v1 reader (assets/places/ir.bin, world.bin)."""
import struct, sys, re, collections
sys.path.insert(0, NJ_ROOT + '/tools/places')
from norm import faKey, latKey, skelFa, skelLat, fixFa, FA_LETTERS, hasFa, faNorm
N = NJ_ROOT
REC = 40
class NJPL:
    def __init__(self, path):
        self.path = path
        d = open(path, 'rb').read()
        if d[:4] == b'NJPZ':   # v12.4: assets/places/ir.bin is NJPZ-packed (tools/places/pack_njpz.py)
            import importlib.util, os
            _s = importlib.util.spec_from_file_location('pack_njpz', os.path.join(os.path.dirname(os.path.abspath(__file__)), '../../tools/places/pack_njpz.py'))
            _m = importlib.util.module_from_spec(_s); _s.loader.exec_module(_m); d = _m.unpack(d)
        assert d[:4] == b'NJPL'
        self.ver, self.cnt, self.ns = struct.unpack_from('<iii', d, 4)
        offs = [struct.unpack_from('<ii', d, 16 + 8 * i) for i in range(self.ns)]
        self.secs = [bytearray(d[o:o + l]) for o, l in offs]
        self.pm = None
    def gs(self, off):
        if off == 0: return ''
        p = self.secs[0]; n = struct.unpack_from('<H', p, off)[0]; return p[off + 2:off + 2 + n].decode('utf-8')
    def rec(self, i):
        rid, lat, lon, nf, ne, pop, ele, adm, kind, flags = struct.unpack_from('<qiiiiihHBB', self.secs[1], REC * i)
        return dict(i=i, id=rid, lat=lat / 1e6, lon=lon / 1e6, fa=self.gs(nf), en=self.gs(ne), pop=pop, adm=adm, kind=kind, flags=flags)
    def adm(self, a):
        if a == 0xFFFF: return None
        nf, ne, par, lev = struct.unpack_from('<iiHB', self.secs[2], 16 * a)
        return dict(fa=self.gs(nf), en=self.gs(ne), par=par, lev=lev, nf=nf)
    def nadm(self): return len(self.secs[2]) // 16
