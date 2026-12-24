# 12.0.11 item 35: launcher + date icons follow the system theme.
# mipmap-anydpi-v26 = LIGHT (parchment bg, navy/bronze glyph); mipmap-night-anydpi-v26 = DARK (night sky, gold glyph). Monochrome kept.
import os as _os; NJ_ROOT = _os.environ.get('NJ_ROOT') or _os.path.abspath(_os.path.join(_os.path.dirname(_os.path.abspath(__file__)), '..'))
import os, re, glob
from PIL import Image
R=NJ_ROOT + '/res'; A=R+'/mipmap-anydpi-v26'; N=R+'/mipmap-night-anydpi-v26'; os.makedirs(N, exist_ok=True)
def ad(bg, fg, mono): return f'''<?xml version="1.0" encoding="utf-8"?>
<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
    <background android:drawable="{bg}"/>
    <foreground android:drawable="{fg}"/>
    <monochrome android:drawable="{mono}"/>
</adaptive-icon>
'''
def w(p, s): open(p, 'w').write(s)
# main launcher
for n in ('ic_launcher', 'ic_launcher_round'):
    w(f'{A}/{n}.xml', ad('@drawable/ic_nj_bg_day', '@drawable/ic_nj_fg_day', '@drawable/ic_nj_mono'))
    w(f'{N}/{n}.xml', ad('@drawable/ic_nj_bg_night', '@drawable/ic_nj_fg_night', '@drawable/ic_nj_mono'))
# colour maps gold-on-night <-> navy-on-parchment (same palette as ic_nj_fg_day / ic_nj_fg_night)
TO_DAY = {'FFE8C46A':'FF9A6A1E', '80E8C46A':'809A6A1E', 'FFF6EBD3':'FF1E2A6B', 'FFFFE6A8':'FFC9831A', 'CCFFFFFF':'CC1E2A6B'}
TO_NIGHT = {v:k for k, v in TO_DAY.items()}
def recolor(src, dst, m):
    s = open(src).read()
    s = re.sub(r'#([0-9A-Fa-f]{8})', lambda x: '#' + m.get(x.group(1).upper(), x.group(1)), s); w(dst, s)
for d in range(1, 32):
    for st in (1, 3):   # night-designed styles → generate day fg
        recolor(f'{R}/drawable/ic_ds{st}_{d}.xml', f'{R}/drawable/ic_ds{st}d_{d}.xml', TO_DAY)
        mono = 'ic_dsmp' if st == 1 else 'ic_dsml'
        w(f'{A}/ic_ds{st}_{d}.xml', ad('@drawable/ic_nj_bg_day', f'@drawable/ic_ds{st}d_{d}', f'@drawable/{mono}_{d}'))
        w(f'{N}/ic_ds{st}_{d}.xml', ad('@drawable/ic_nj_bg_night', f'@drawable/ic_ds{st}_{d}', f'@drawable/{mono}_{d}'))
    # style 2 is day-designed → generate night fg
    recolor(f'{R}/drawable/ic_ds2_{d}.xml', f'{R}/drawable/ic_ds2n_{d}.xml', TO_NIGHT)
    w(f'{A}/ic_ds2_{d}.xml', ad('@drawable/ic_nj_bg_day', f'@drawable/ic_ds2_{d}', f'@drawable/ic_dsmp_{d}'))
    w(f'{N}/ic_ds2_{d}.xml', ad('@drawable/ic_nj_bg_night', f'@drawable/ic_ds2n_{d}', f'@drawable/ic_dsmp_{d}'))
    # classic raster date icons ic_d_N: gold digits (255,214,110) on night sky → navy digits on parchment for light mode
    for dens in ('mdpi', 'hdpi', 'xhdpi', 'xxhdpi', 'xxxhdpi'):
        p = f'{R}/mipmap-{dens}/ic_dfg_{d}.png'
        if not os.path.exists(p): continue
        im = Image.open(p).convert('RGBA'); px = im.load()
        for y in range(im.size[1]):
            for x in range(im.size[0]):
                r, g, b, a = px[x, y]
                if a: px[x, y] = (0x1E, 0x2A, 0x6B, a) if (r > 200 and g > 150) else (r, g, b, a)
        im.save(f'{R}/mipmap-{dens}/ic_dfgl_{d}.png', optimize=True)
    w(f'{A}/ic_d_{d}.xml', ad('@drawable/ic_nj_bg_day', f'@mipmap/ic_dfgl_{d}', f'@mipmap/ic_dmono_{d}'))
    w(f'{N}/ic_d_{d}.xml', ad('@mipmap/ic_launcher_bg', f'@mipmap/ic_dfg_{d}', f'@mipmap/ic_dmono_{d}'))
print('ok', len(os.listdir(A)), len(os.listdir(N)))
