import sys,io,os,numpy as np
from PIL import Image
from skimage.metrics import structural_similarity as ssim
name=sys.argv[1]; thr=float(sys.argv[2]) if len(sys.argv)>2 else .985
im=Image.open(name).convert('RGB'); a=np.asarray(im.convert('L'),dtype=np.float32)
# downsample for SSIM speed on 4k
def lum(img): return np.asarray(img.convert('L'),dtype=np.float32)
orig=os.path.getsize(name); best=None
for q in (90,85,80,75,70,65,60):
    b=io.BytesIO(); im.save(b,'WEBP',quality=q,method=6); n=b.tell()
    if n>=orig: continue
    b.seek(0); s=ssim(a,lum(Image.open(b)),data_range=255)
    print(name,q,n,round(s,4),flush=True)
    if s>=thr: best=(q,n,s,b.getvalue())
    else: break
if best:
    open('/workspace/work/size/tex/'+name,'wb').write(best[3]); print('BEST',name,orig,'->',best[1],'q',best[0],'ssim',round(best[2],4))
else: print('KEEP',name,orig)
