# v9: rebuild the shape families of the status icons without SVG arcs (cubic Béziers only) and with the shape drawn clockwise
# (counter-clockwise; checked: TrueType digit outlines are clockwise on screen after the y-flip) while TrueType digit outlines end up counter-clockwise after the y-flip → digits are holes under BOTH evenOdd and nonZero.
import os as _os; NJ_ROOT = _os.environ.get('NJ_ROOT') or _os.path.abspath(_os.path.join(_os.path.dirname(_os.path.abspath(__file__)), '..'))
import sys; sys.argv=['x']
exec(open(NJ_ROOT + '/tools7/stat_icons.py').read().split("for d in range(1,32):")[0])   # helpers only (outline, vec, fonts)
k=0.5523
def circle(cx,cy,r,cw=True):
    c=k*r
    if cw: return f'M{cx},{cy-r}C{cx+c},{cy-r} {cx+r},{cy-c} {cx+r},{cy}C{cx+r},{cy+c} {cx+c},{cy+r} {cx},{cy+r}C{cx-c},{cy+r} {cx-r},{cy+c} {cx-r},{cy}C{cx-r},{cy-c} {cx-c},{cy-r} {cx},{cy-r}Z '
    return f'M{cx},{cy-r}C{cx-c},{cy-r} {cx-r},{cy-c} {cx-r},{cy}C{cx-r},{cy+c} {cx-c},{cy+r} {cx},{cy+r}C{cx+c},{cy+r} {cx+r},{cy+c} {cx+r},{cy}C{cx+r},{cy-c} {cx+c},{cy-r} {cx},{cy-r}Z '
def squircle(x0,y0,x1,y1,r):   # counter-clockwise on screen (opposite to the digit outlines)
    c=k*r
    return (f'M{x0+r},{y0}C{x0+r-c},{y0} {x0},{y0+r-c} {x0},{y0+r}V{y1-r}C{x0},{y1-r+c} {x0+r-c},{y1} {x0+r},{y1}'
            f'H{x1-r}C{x1-r+c},{y1} {x1},{y1-r+c} {x1},{y1-r}V{y0+r}C{x1},{y0+r-c} {x1-r+c},{y0} {x1-r},{y0}Z ')
def squircle_cw(x0,y0,x1,y1,r):
    c=k*r
    return (f'M{x0+r},{y0}H{x1-r}C{x1-r+c},{y0} {x1},{y0+r-c} {x1},{y0+r}V{y1-r}C{x1},{y1-r+c} {x1-r+c},{y1} {x1-r},{y1}'
            f'H{x0+r}C{x0+r-c},{y1} {x0},{y1-r+c} {x0},{y1-r}V{y0+r}C{x0},{y0+r-c} {x0+r-c},{y0} {x0+r},{y0}Z ')
FB=TTFont(NJ_ROOT + '/assets/fonts/Vazirmatn-Black.ttf')
for d in range(1,32):
    for lang in ('fa','en'):
        t=''.join(FA[int(c)] for c in str(d)) if lang=='fa' else str(d)
        inner=outline(t,24,12,12.1, 11.5 if lang=='fa' else 10.5, 15.5)
        vec(f'ic_statc_{lang}_{d}', [(circle(12,12,11.2,False)+inner,'evenOdd')])
        vec(f'ic_stats_{lang}_{d}', [(squircle(1,1,23,23,6)+inner,'evenOdd')])
        small=outline(t,24,12,12.1, 10.5 if lang=='fa' else 9.5, 13.5)
        vec(f'ic_statr_{lang}_{d}', [(circle(12,12,10.8)+circle(12,12,8.9,False),'evenOdd'),(small,'nonZero')])
print('v9 shapes ok')
