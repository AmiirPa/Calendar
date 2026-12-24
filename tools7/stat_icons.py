# Generates status-bar small icons ic_stat_{fa,en}_{1..31} (+ ring variants ic_statr_*) as VectorDrawables from Vazirmatn Black outlines.
# Monochrome white on transparent: the system tints them; works in the status bar, the shade and on AOD.
import os as _os; NJ_ROOT = _os.environ.get('NJ_ROOT') or _os.path.abspath(_os.path.join(_os.path.dirname(_os.path.abspath(__file__)), '..'))
from fontTools.ttLib import TTFont
from fontTools.pens.svgPathPen import SVGPathPen
from fontTools.pens.transformPen import TransformPen
from fontTools.pens.boundsPen import BoundsPen
import os
F=NJ_ROOT + '/assets/fonts/Vazirmatn-Black.ttf'
f=TTFont(F); gs=f.getGlyphSet(); cmap=f.getBestCmap()
OUT=NJ_ROOT + '/res/drawable'; os.makedirs(OUT,exist_ok=True)
FA='۰۱۲۳۴۵۶۷۸۹'
def outline(text, box, cx, cy, maxh, maxw):
    names=[cmap[ord(ch)] for ch in text]
    adv=[gs[n].width for n in names]
    # bounds
    bp=BoundsPen(gs); x=0
    for n,a in zip(names,adv):
        tp=TransformPen(bp,(1,0,0,1,x,0)); gs[n].draw(tp); x+=a
    xmin,ymin,xmax,ymax=bp.bounds
    w=xmax-xmin; h=ymax-ymin
    sc=min(maxh/h, maxw/w)
    pen=SVGPathPen(gs); x=0
    for n,a in zip(names,adv):
        # font y-up → svg y-down, centre in box
        t=(sc,0,0,-sc, cx-(xmin+w/2)*sc + x*sc, cy+(ymin+h/2)*sc)
        tp=TransformPen(pen,t); gs[n].draw(tp); x+=a
    return pen.getCommands()
def vec(name, paths):
    body=''.join('<path android:fillColor="#FFFFFFFF" android:fillType="%s" android:pathData="%s"/>\n'%(ft,d) for d,ft in paths)
    open(f'{OUT}/{name}.xml','w').write('<?xml version="1.0" encoding="utf-8"?>\n<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="24dp" android:height="24dp" android:viewportWidth="24" android:viewportHeight="24">\n'+body+'</vector>\n')
ring='M12,1.2A10.8,10.8 0 1,1 11.99,1.2Z M12,3.1A8.9,8.9 0 1,0 12.01,3.1Z'
for d in range(1,32):
    for lang in ('fa','en'):
        t=''.join(FA[int(c)] for c in str(d)) if lang=='fa' else str(d)
        big=outline(t,24,12,12.2, 17.5 if lang=='fa' else 16, 22.5)
        vec(f'ic_stat_{lang}_{d}', [(big,'nonZero')])
        small=outline(t,24,12,12.1, 10.5 if lang=='fa' else 9.5, 13.5)
        vec(f'ic_statr_{lang}_{d}', [(ring,'evenOdd'),(small,'nonZero')])
print('ok')

# v8: filled-circle (digits cut out), filled squircle, and lighter weights (Bold / Medium) for the number-only icon
circ='M12,0.8A11.2,11.2 0 1,1 11.99,0.8Z '
sq='M7,1H17A6,6 0 0 1 23,7V17A6,6 0 0 1 17,23H7A6,6 0 0 1 1,17V7A6,6 0 0 1 7,1Z '
FB=TTFont(NJ_ROOT + '/assets/fonts/Vazirmatn-Bold.ttf'); FM=TTFont(NJ_ROOT + '/assets/fonts/Vazirmatn-Regular.ttf')
def withfont(ft, fn):
    global gs, cmap
    o=(gs,cmap); gs=ft.getGlyphSet(); cmap=ft.getBestCmap()
    try: return fn()
    finally: gs,cmap=o
for d in range(1,32):
    for lang in ('fa','en'):
        t=''.join(FA[int(c)] for c in str(d)) if lang=='fa' else str(d)
        inner=outline(t,24,12,12.1, 11.5 if lang=='fa' else 10.5, 15.5)
        vec(f'ic_statc_{lang}_{d}', [(circ+inner,'evenOdd')])
        vec(f'ic_stats_{lang}_{d}', [(sq+inner,'evenOdd')])
        vec(f'ic_statb_{lang}_{d}', [(withfont(FB, lambda: outline(t,24,12,12.2, 17.5 if lang=='fa' else 16, 22.5)),'nonZero')])
        vec(f'ic_statm_{lang}_{d}', [(withfont(FM, lambda: outline(t,24,12,12.2, 17.5 if lang=='fa' else 16, 22.5)),'nonZero')])
print('v8 ok')
