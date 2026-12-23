#!/usr/bin/env python3
"""v13.2 size: recompress an APK's entries with Zopfli (a better DEFLATE encoder — same format, decoded by the same inflater,
byte-identical content; only the zip container changes). repack.py <in.apk> <out.apk> <cache dir>
  - entries that must stay STORED stay stored: resources.arsc (Android 11+ requires it uncompressed), audio opened with
    openFd() (ogg/opus/mp3), already-compressed images (webp/png/jpg) and packed data (.gz/.lz);
  - every other entry is written DEFLATEd with Zopfli when that is smaller than storing it, else stored;
  - each compressed stream is cached by SHA-256 of the content (+ iterations), so rebuilds only compress what changed;
  - NJ_ZOP_BUDGET (seconds, default 95): entries still uncompressed when the budget runs out are written with zlib level 9
    instead (a valid, slightly larger APK) and the run says so — run the stage again to finish (cached work is kept).
The output keeps the entry order, names, timestamps and CRC-32 of the input; run zipalign afterwards. Without the zopfli
module the APK is written with zlib level 9 (still valid). Verified: every entry's bytes are re-read and compared."""
import os, sys, zipfile, zlib, struct, hashlib, time
from concurrent.futures import ProcessPoolExecutor
try:
    import zopfli.zlib as _zz
except ImportError:
    _zz = None

KEEP_STORED_EXT = ('.ogg', '.opus', '.mp3', '.webp', '.png', '.jpg', '.jpeg', '.gz', '.lz')
def keep_stored(n): return n == 'resources.arsc' or n.lower().endswith(KEEP_STORED_EXT)
def iters(n): return 15 if n <= (1 << 20) else 5 if n <= (4 << 20) else 1

def zop(args):
    data, it = args
    return _zz.compress(data, numiterations=it)[2:-4]   # strip the zlib header/adler → raw deflate

def raw_deflate(data, level=9):
    c = zlib.compressobj(level, zlib.DEFLATED, -15, 9); return c.compress(data) + c.flush()

def main():
    src, dst, cache = sys.argv[1:4]; os.makedirs(cache, exist_ok=True)
    budget = float(os.environ.get('NJ_ZOP_BUDGET', '95')); t0 = time.time()
    zin = zipfile.ZipFile(src); infos = zin.infolist()
    datas = [zin.read(i) for i in infos]
    plan = {}   # index -> cache path
    todo = []
    for k, (i, d) in enumerate(zip(infos, datas)):
        if keep_stored(i.filename) or len(d) < 64: continue
        it = iters(len(d)); h = hashlib.sha256(d).hexdigest()
        cp = os.path.join(cache, f'{h}.z{it if _zz else "zlib"}')
        plan[k] = cp
        if not os.path.exists(cp): todo.append((len(d), k, it))
    todo.sort(reverse=True)
    late = 0
    if todo and _zz:
        ex = ProcessPoolExecutor(max_workers=os.cpu_count() or 2)
        futs = {k: ex.submit(zop, (datas[k], it)) for _, k, it in todo}
        for k, f in futs.items():
            left = budget - (time.time() - t0)
            try: r = f.result(timeout=max(0.1, left))
            except Exception:
                late += 1; continue
            open(plan[k] + '.tmp', 'wb').write(r); os.replace(plan[k] + '.tmp', plan[k])
        if late:
            for p in list(getattr(ex, '_processes', {}).values()): p.terminate()
        ex.shutdown(wait=not late, cancel_futures=True)
    elif todo:
        for _, k, it in todo: open(plan[k], 'wb').write(raw_deflate(datas[k]))
    # write the zip (local headers without data descriptors; same order/names/times/CRC)
    out = open(dst + '.tmp', 'wb'); central = []; nz = ns = 0
    for k, (i, d) in enumerate(zip(infos, datas)):
        crc = zlib.crc32(d) & 0xFFFFFFFF; method = 0; body = d
        if k in plan:
            c = open(plan[k], 'rb').read() if os.path.exists(plan[k]) else raw_deflate(d)
            if len(c) < len(d): method, body = 8, c
        nz += method == 8; ns += method == 0
        name = i.filename.encode('utf-8'); dt = i.date_time
        dtime = (dt[3] << 11) | (dt[4] << 5) | (dt[5] // 2); ddate = ((dt[0] - 1980) << 9) | (dt[1] << 5) | dt[2]
        off = out.tell()
        out.write(struct.pack('<IHHHHHIIIHH', 0x04034b50, 20, 0x0800 if i.flag_bits & 0x800 else 0, method, dtime, ddate, crc, len(body), len(d), len(name), 0) + name + body)
        central.append(struct.pack('<IHHHHHHIIIHHHHHII', 0x02014b50, 20, 20, 0x0800 if i.flag_bits & 0x800 else 0, method, dtime, ddate, crc, len(body), len(d), len(name), 0, 0, 0, 0, i.external_attr, off) + name)
    cd = out.tell(); cdata = b''.join(central); out.write(cdata)
    out.write(struct.pack('<IHHHHIIH', 0x06054b50, 0, 0, len(central), len(central), len(cdata), cd, 0)); out.close()
    # verify: same entries, same bytes
    zo = zipfile.ZipFile(dst + '.tmp')
    assert [x.filename for x in zo.infolist()] == [x.filename for x in infos]
    for x, d in zip(zo.infolist(), datas): assert zo.read(x) == d, x.filename
    os.replace(dst + '.tmp', dst)
    msg = f'[repack] {os.path.getsize(src)} -> {os.path.getsize(dst)} bytes ({nz} deflated, {ns} stored)'
    if not _zz: msg += ' — zopfli module missing: zlib level 9 used (pip install zopfli for the smaller APK)'
    if late: msg += f' — {late} entr{"y" if late == 1 else "ies"} not finished in the {budget:.0f} s budget (zlib used); run again to finish'
    print(msg)
    if late: sys.exit(3)

if __name__ == '__main__':
    main()
