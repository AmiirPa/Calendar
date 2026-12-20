"""Census 1395 (Statistical Centre of Iran, via web.archive.org) abadi/city population -> work/cn95.tsv
cols: prov_code county_code bakhsh_code dehcity_code abadi_code recordtype county_name dehcity_name name households population"""
import openpyxl, glob
out=open('work/cn95.tsv','w',encoding='utf-8'); n=0
for f in sorted(glob.glob('raw/cn95/*.xlsx')):
    ws=openpyxl.load_workbook(f,read_only=True).worksheets[0]
    for r in ws.iter_rows(min_row=3, values_only=True):
        if not r or r[11] is None: continue
        rec=str(r[11]).strip()
        if rec not in ('5','6','8'): continue
        s=lambda x:(str(x).strip() if x is not None else '')
        name = s(r[10]) if rec in ('6','8') else s(r[7])
        hh=r[14]; pop=r[15]
        pop = pop if isinstance(pop,(int,float)) else -1   # '*' = <=3 households (confidential)
        out.write('\t'.join([s(r[0]),s(r[2]),s(r[4]),s(r[6]),s(r[9]),rec,s(r[3]),s(r[7]),name,str(hh if isinstance(hh,(int,float)) else -1),str(int(pop))])+'\n'); n+=1
print(n)
