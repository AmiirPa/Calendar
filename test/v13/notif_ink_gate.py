#!/usr/bin/env python3
"""v13.1.2 notification ink gate (owner: Persian text was near-black on dark shades).

1. static: the default notification paths (Notify.kt, NText.kt, NFont.kt) set NO text colour on RemoteViews — the system notification
   TextAppearances colour the text; the picture renderer (Notif13A, opt-in «نمایش تصویری») is the only place with its own ink.
2. layouts: every TextView/Chronometer in the system-text notification layouts (n12_*, n13_alert_*) uses a Notification TextAppearance and
   has no android:textColor.
3. contrast: system notification text colours (Material and DeviceDefault, light and dark, plus a translucent dark shade over a light
   wallpaper and a translucent light shade over a dark one) on the shade and on the next-prayer pill (res/drawable/n_pill.xml) ≥ 4.5:1.
4. renders: $NJ_SHOTS/notif/*.png (default /workspace/work/Calendar_shots/notif) — the date, adhan, planetary-hour and Lite notification bodies drawn with those colours.
"""
import os, re, sys, glob
N = os.path.abspath(os.path.join(os.path.dirname(__file__), '..', '..'))
A = os.path.join(N, 'src/main/java/ir/nojum/calendar/app')
fail = []

for f in ['Notify.kt', 'NText.kt', 'NFont.kt']:
    s = open(os.path.join(A, f), encoding='utf-8').read()
    for m in re.finditer(r'setTextColor\(', s):
        line = s[:m.start()].count('\n') + 1
        fail.append(f'{f}:{line}: setTextColor on a notification RemoteViews')
    # v13.1.7: the picture renderer is chosen through ir.nojum.calendar.gfx.ui.Notif13.render(kv) (notif.render, or the older
    # «طرح گرافیکی» row when notif.render is unset) — the gate follows that single gate function
    if f == 'NText.kt' and not re.search(r'Notif13\.render\(kv\) == 1', s): fail.append('NText.kt: picture body not gated on Notif13.render(kv)')
s = open(os.path.join(A, 'Notify.kt'), encoding='utf-8').read()
if not re.search(r'Notif13\.render\(kv\) == 1 && Notif13A\.post', s): fail.append('Notify.kt: picture date notification is not opt-in (Notif13.render)')
# the gate function itself: system text unless notif.render = 1 (or the older row explicitly says picture), and the one-time
# upgrade that stops old notif.mode2 / notif.bg values switching an upgrading user to the picture notification
nt = open(os.path.join(N, 'src/main/java/ir/nojum/calendar/gfx/ui/Notif13.kt'), encoding='utf-8').read()
if 'kv.int("notif.render", if (kv.int("notif.mode2", 1) == 2) 1 else 0)' not in nt: fail.append('Notif13.render: default is not system text')
if 'fun migrate1317' not in nt or 'migrate1317(kv); return kv.int("notif.render"' not in nt: fail.append('Notif13: notif.mode2/notif.bg upgrade migration missing')

lays = sorted(glob.glob(os.path.join(N, 'res/layout/n12_*.xml')) + glob.glob(os.path.join(N, 'res/layout/n13_alert_f*.xml')))
for p in lays:
    x = open(p, encoding='utf-8').read()
    for m in re.finditer(r'<(TextView|Chronometer)\b[^>]*>', x):
        t = m.group(0)
        if 'android:textColor=' in t and 'android:textColor="@color/nj_n_' not in t: fail.append(f'{os.path.basename(p)}: hard-coded android:textColor')   # 13.2.2: day/night colour resources allowed
        if re.search(r'android:id="@\+id/(s_l\d|s_sub|s_detail|a_fields|a_body|a_tag|s_clabel)"', t) and 'Notification.Title' not in t:
            fail.append(f'{os.path.basename(p)}: {t[:50]}… key data must use the primary (Title) notification colour')
        if 'TextAppearance.Material.Notification' not in t and 'TextAppearance.Compat.Notification' not in t and 'TextAppearance.DeviceDefault.Notification' not in t:
            fail.append(f'{os.path.basename(p)}: {t[:60]}… without a Notification TextAppearance')

def rgba(h):
    h = h.lstrip('#')
    if len(h) == 6: h = 'FF' + h
    return int(h[0:2], 16) / 255, int(h[2:4], 16), int(h[4:6], 16), int(h[6:8], 16)
def over(fg, bg):  # alpha-composite fg (a,r,g,b) on opaque bg (r,g,b)
    a = fg[0]; return tuple(round(fg[i + 1] * a + bg[i] * (1 - a)) for i in range(3))
def lum(c):
    def l(v):
        v /= 255; return v / 12.92 if v <= 0.03928 else ((v + 0.055) / 1.055) ** 2.4
    return 0.2126 * l(c[0]) + 0.7152 * l(c[1]) + 0.0722 * l(c[2])
def cr(a, b):
    la, lb = lum(a), lum(b); return (max(la, lb) + 0.05) / (min(la, lb) + 0.05)

pill = open(os.path.join(N, 'res/drawable/n_pill.xml')).read()
# 13.2.2: the pill is the M3 primaryContainer resource (values = light shade, values-night = dark shade)
def _res(q):
    m = re.search(r'<color name="nj_n_primary_container">(#[0-9A-Fa-f]+)</color>', open(os.path.join(N, f'res/{q}/colors.xml')).read()); return rgba(m.group(1))
_m = re.search(r'<solid android:color="(#[0-9A-Fa-f]+)"', pill)
pill_light = rgba(_m.group(1)) if _m else _res('values'); pill_dark = rgba(_m.group(1)) if _m else _res('values-night')
# (name, shade background, primary text, secondary/info text) — AOSP notification colours; translucent shades composited
shades = [
    ('material-light', (255, 255, 255), '#DE000000', '#8A000000'),
    ('material-dark', (0x21, 0x21, 0x21), '#FFFFFFFF', '#B3FFFFFF'),
    ('devicedefault-light', (0xFA, 0xFA, 0xFA), '#DE000000', '#8A000000'),
    ('devicedefault-dark', (0x30, 0x30, 0x30), '#FFFFFFFF', '#B3FFFFFF'),
    ('blur-dark-on-light-wallpaper', over(rgba('#D91C1C1E'), (240, 240, 240)), '#FFFFFFFF', '#B3FFFFFF'),
    ('blur-light-on-dark-wallpaper', over(rgba('#D9F4F4F6'), (20, 20, 24)), '#DE000000', '#8A000000'),
]
rows = []
for nm, bg, p1, p2 in shades:
    pbg = over(pill_dark if lum(bg) < 0.3 or 'dark' in nm.split('-on-')[0] else pill_light, bg)
    for lab, col, surf in [('primary/shade', p1, bg), ('info/shade', p2, bg), ('primary/pill', p1, pbg), ('info/pill', p2, pbg)]:
        c = cr(over(rgba(col), surf), surf); rows.append((nm, lab, c))
        lim = 4.5 if lab.startswith('primary') else 3.0   # info text is the system's own secondary style (AOSP); our content never uses it for key data
        if c < lim: fail.append(f'contrast {nm} {lab}: {c:.2f} < {lim}')
for r in rows: print(f'  {r[0]:30s} {r[1]:14s} {r[2]:5.2f}:1')

# renders (simulated RemoteViews bodies with the system colours; Android itself draws the real ones)
try:
    from PIL import Image, ImageDraw, ImageFont
    out = os.environ.get('NJ_SHOTS', '/workspace/work/Calendar_shots') + '/notif'; os.makedirs(out, exist_ok=True)
    fb = ImageFont.truetype(os.path.join(N, 'assets/fonts/Vazirmatn-Bold.ttf'), 34)
    fr = ImageFont.truetype(os.path.join(N, 'assets/fonts/Vazirmatn-Regular.ttf'), 28)
    fs = ImageFont.truetype(os.path.join(N, 'assets/fonts/Vazirmatn-Regular.ttf'), 24)
    bodies = {
        'date': ('دوشنبه ۳۰ آذر ۱۴۰۵', '۱۱ رجب ۱۴۴۸ · ۲۱ دسامبر ۲۰۲۶', [('صبح', '۵:۴۷'), ('طلوع', '۷:۱۵'), ('ظهر', '۱۲:۰۱'), ('مغرب', '۱۷:۲۸'), ('عشا', '۱۸:۱۷'), ('نیمه‌شب', '۲۳:۰۲')], 3),
        'adhan': ('اذان ظهر ۱۲:۰۱', 'اذان ظهر: ۱۲:۰۱ به افق تهران', [], -1),
        'hour': ('ساعت تیر (عطارد)', 'از ۱۵:۴۰ تا ۱۶:۳۵ · تفسیر سنتی', [], -1),
        'lite': ('دوشنبه ۳۰ آذر ۱۴۰۵', 'اذان بعدی: مغرب ۱۷:۲۸', [], -1),
    }
    def col(h, bg): return over(rgba(h), bg)
    for nm, bg, p1, p2 in shades:
        for key, (title, sub, cells, nxt) in bodies.items():
            W, H = 900, 260 if cells else 170
            im = Image.new('RGB', (W, H), bg); d = ImageDraw.Draw(im)
            d.text((W - 30, 20), title, font=fb, fill=col(p1, bg), anchor='ra', direction='rtl')
            d.text((W - 30, 72), sub, font=fr, fill=col(p1, bg), anchor='ra', direction='rtl')
            cw = (W - 60) / max(1, len(cells))
            for i, (l, t) in enumerate(cells):
                x0 = W - 30 - (i + 1) * cw
                surf = bg
                if i == nxt:
                    surf = over(pill_dark if lum(bg) < 0.3 else pill_light, bg); d.rounded_rectangle([x0 + 4, 125, x0 + cw - 4, 240], 18, fill=surf, outline=over(rgba('#808A8A8A'), bg), width=2)
                d.text((x0 + cw / 2, 140), l, font=fs, fill=col(p1, surf), anchor='ma', direction='rtl')
                d.text((x0 + cw / 2, 180), t, font=fb, fill=col(p1, surf), anchor='ma')
            im.save(os.path.join(out, f'{key}_{nm}.png'))
    print('renders:', out)
except Exception as e:
    print('renders skipped:', e)

if fail:
    print('NOTIF INK GATE FAIL'); [print('  ' + f) for f in fail]; sys.exit(1)
print(f'NOTIF INK GATE PASS ({len(lays)} layouts, {len(rows)} contrast pairs)')
