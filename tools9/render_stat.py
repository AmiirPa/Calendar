# Renders every res/drawable/ic_stat*.xml VectorDrawable to PNG (cairosvg) as contact sheets:
# white-on-dark (status bar) and dark-on-light (light shade) — to verify the digits are visible.
import os as _os; NJ_ROOT = _os.environ.get('NJ_ROOT') or _os.path.abspath(_os.path.join(_os.path.dirname(_os.path.abspath(__file__)), '..'))
import re, glob, io, os, sys, cairosvg
from PIL import Image, ImageDraw
R=NJ_ROOT + '/res/drawable'; OUT=sys.argv[1] if len(sys.argv)>1 else NJ_ROOT + '/v9shots'
fams=sorted({re.sub(r'_\d+\.xml$','',os.path.basename(p)) for p in glob.glob(R+'/ic_stat*_[0-9]*.xml')})
def svg(xml, color):
    paths=re.findall(r'<path([^>]*)/>', xml); body=''
    for p in paths:
        d=re.search(r'pathData="([^"]*)"',p).group(1); ft=re.search(r'fillType="([^"]*)"',p)
        rule='evenodd' if ft and ft.group(1).lower()=='evenodd' else 'nonzero'
        body+=f'<path fill="{color}" fill-rule="{rule}" d="{d}"/>'
    return f'<svg xmlns="http://www.w3.org/2000/svg" width="96" height="96" viewBox="0 0 24 24">{body}</svg>'
S=72
for bgc,fg,tag in (((20,20,24),'#FFFFFF','dark'),((236,236,240),'#1A1A1A','light')):
    sheet=Image.new('RGB',(S*31+120, S*len(fams)+10),bgc); dr=ImageDraw.Draw(sheet)
    for r,fam in enumerate(fams):
        dr.text((4,r*S+30),fam.replace('ic_stat',''),fill=(200,60,60))
        for d in range(1,32):
            xml=open(f'{R}/{fam}_{d}.xml').read()
            png=cairosvg.svg2png(bytestring=svg(xml,fg).encode(),output_width=S-8,output_height=S-8)
            im=Image.open(io.BytesIO(png)).convert('RGBA'); sheet.paste(im,(110+(d-1)*S, r*S+4),im)
    sheet.save(f'{OUT}/status_icons_{tag}.png'); print(tag, fams)
