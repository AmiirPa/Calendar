# v12.1 catalogue assets: assets/v121/hip_ext.tsv (Hipparcos I/239 via VizieR: Plx, e_Plx, SpType, B-V, HvarType, MultFlag for V<7.2),
# assets/v121/dso.tsv (OpenNGC, CC-BY-SA 4.0: every Messier object + NGC/IC with V≤11 or B≤12; type, RA/Dec J2000, size, mag, const, names)
import csv,re
out=open('assets/v121/hip_ext.tsv','w',encoding='utf-8'); out.write('#HIP\tplx_mas\te_plx\tsptype\tbv\tvar\tmult\t# Hipparcos Main Catalogue (ESA 1997), VizieR I/239\n')
n=0
for l in open('dl121/hip2.tsv',encoding='utf-8'):
    if l.startswith('#') or not l.strip() or l.startswith('HIP') or l.startswith('-') or l.startswith(' \t') : continue
    p=l.rstrip('\n').split('\t')
    if len(p)<8 or not p[0].strip().isdigit(): continue
    out.write('\t'.join([p[0].strip(),p[2].strip(),p[3].strip(),p[4].strip(),p[5].strip(),p[6].strip(),p[7].strip()])+'\n'); n+=1
out.close(); print('hip',n)
TYPES={'*':'ستاره','**':'ستاره‌ی دوتایی','*Ass':'مجمع ستاره‌ای','OCl':'خوشه‌ی باز','GCl':'خوشه‌ی کروی','Cl+N':'خوشه و سحابی','G':'کهکشان','GPair':'جفت کهکشان','GTrpl':'سه‌تایی کهکشان','GGroup':'گروه کهکشان','PN':'سحابی سیاره‌نما','HII':'ناحیه‌ی HII','DrkN':'سحابی تاریک','EmN':'سحابی گسیلی','Neb':'سحابی','RfN':'سحابی بازتابی','SNR':'بقایای ابرنواختر','Nova':'نواختر','NonEx':'ناموجود','Dup':'تکراری','Other':'دیگر'}
def deg(ra,dec):
    h,m,s=ra.split(':'); r=(int(h)+int(m)/60+float(s)/3600)*15
    sg=-1 if dec.startswith('-') else 1; d,mm,ss=dec.lstrip('+-').split(':'); return r, sg*(int(d)+int(mm)/60+float(ss)/3600)
rows=[]
for fn in ('dl121/NGC.csv','dl121/addendum.csv'):
    for r in csv.DictReader(open(fn,encoding='utf-8'),delimiter=';'):
        M=r.get('M','').strip()
        if r['Name']=='NGC5866': M='102'  # M102 identity disputed; most catalogues (SEDS) take NGC 5866 — labelled in the UI
        if (r['Type'] in ('NonEx','Dup','*','**','Other','Nova') and not M) or not r['RA']: continue
        v=r['V-Mag'].strip(); b=r['B-Mag'].strip()
        mag=float(v) if v else (float(b) if b else 99)
        if not M and not (v and float(v)<=11) and not (b and float(b)<=12): continue
        ra,dec=deg(r['RA'],r['Dec'])
        nm=r['Name']; nm=re.sub(r'^(NGC|IC)0*',r'\1 ',nm)
        rows.append((('M %d'%int(M)) if M else '',nm,TYPES.get(r['Type'],r['Type']),'%.4f'%ra,'%.4f'%dec,r['Const'],r['MajAx'],r['MinAx'],'%.1f'%mag if mag<99 else '',r['SurfBr'],r['Hubble'],r['Common names'].replace('\t',' ')))
# Messier objects that OpenNGC does not list under an NGC/IC name (M40, M45 …) come from addendum.csv
rows.sort(key=lambda x:(0 if x[0] else 1, int(x[0][2:]) if x[0] else 0, x[1]))
with open('assets/v121/dso.tsv','w',encoding='utf-8') as f:
    f.write('#M\tname\ttype\tra\tdec\tconst\tmajax_arcmin\tminax\tmag\tsurfbr\thubble\tcommon\t# OpenNGC (M. Verga), CC-BY-SA-4.0\n')
    for r in rows: f.write('\t'.join(r)+'\n')
print('dso',len(rows),'messier',len({r[0] for r in rows if r[0]}))
