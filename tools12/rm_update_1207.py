#!/usr/bin/env python3
import os as _os; NJ_ROOT = _os.environ.get('NJ_ROOT') or _os.path.abspath(_os.path.join(_os.path.dirname(_os.path.abspath(__file__)), '..'))
"""v12.0.7: marks REQUESTS_MASTER rows finished in this run (status + evidence). Keeps a backup."""
import csv, shutil, sys, collections
N=NJ_ROOT; P=f'{N}/docs/REQUESTS_MASTER.tsv'; shutil.copy(P, f'{N}/removed_assets/REQUESTS_MASTER.pre1207.tsv')
E={  # id: (new status, evidence)
 'R0710':('DONE','12.0.7 feat9/Pages1206.kt SunMoonCharts «مسیر خورشید در چهار فصل» (Seasons.year + RiseSet.horizontal هر ۱۰ دقیقه)؛ v12shots/v1207/*_smc1.png؛ checker v12shots/v1207/check/'),
 'R0715':('DONE','12.0.7 Pages1206 «سمت خورشید امروز»؛ v12shots/v1207/*_smc2.png'),
 'R0712':('DONE','12.0.7 Pages1206 «ساعت سایه» (شاخص ۱ متری، طول و سو هر ساعت)؛ v12shots/v1207/*_smc*.png'),
 'R0728':('DONE','12.0.7 Pages1206 «ارتفاع ماه در شب امشب» (غروب تا طلوع)؛ v12shots/v1207/*_smc*.png'),
 'R0731':('DONE','12.0.7 Pages1206 «اندازه‌ی ظاهری ماه در حضیض و اوج» (ELP-MPP02، دقت نیم‌ساعت)؛ v12shots/v1207/*_smc*.png'),
 'R1454':('DONE','12.0.7 Pages1206 TelescopeCalc (بزرگ‌نمایی، نسبت کانونی، مردمک خروجی، میدان واقعی، نورگیری، دیوز، ریلی)؛ v12shots/v1207/*_tel1.png'),
 'R1456':('DONE','12.0.7 Pages1206 «قرص ایری» (2J₁(x)/x)² با J1 انتگرالی؛ v12shots/v1207/*_tel2.png'),
 'R0746':('DONE','12.0.7 Pages1206 PlanetCompare «مقیاس اندازه‌ی سیارات» (شعاع میانگین gfx/data Body)؛ v12shots/v1207/*_pc1.png'),
 'R0744':('DONE','12.0.7 Pages1206 «سرعت میانگین مداری» (کپلر ۳ از دوره‌ها)؛ v12shots/v1207/*_pc1.png'),
 'R0749':('DONE','12.0.7 Pages1206 «حلقه‌ی حرکت رجعی» (Transits.stations + VSOP87 روزانه، ۵ سیاره)؛ v12shots/v1207/*_pc2.png'),
}
UPD={  # status unchanged, evidence appended
 'R0806':'؛ 12.0.6: مکان ظاهری ستارگان (تقدیم+رقص محوری+ابیراهی) + شکست جو، اعتبارسنجی docs/planetarium_validation.md (≤۱٫۷″ با JPL Horizons)',
 'R1451':'؛ 12.0.6: astro/Apparent.kt رقص محوری و ابیراهی برای ستارگان؛ docs/planetarium_validation.md',
 'R0086':'؛ 12.0.6: ویجت «ساعت و تاریخ (۸ سبک)» با TextClock/AnalogClock (gfx/ui/WClock12.kt، v12shots/v1206/c12/)',
 'R0041':'؛ 12.0.6: W12Clock با ۸ سبک و انتخاب‌گر پیش‌نمایش‌دار',
 'R0105':'؛ 12.0.6: docs/battery_v1206.md (همه‌ی بیدارباش‌ها؛ بدون حلقه‌ی فریم وقتی پنجره دیده نمی‌شود)؛ روی گوشی اندازه‌گیری نشده',
 'R0021':'؛ 12.0.6: تزئینات «نجومی کلاسیک» (gfx/ui/AstralArt.kt، v12shots/v1206min/a*_*.png)',
 'R0080':'؛ 12.0.6: صفحه‌ی ساعت ویجت اسطرلابی (WClock12 سبک ۱) و حلقه‌ی اسطرلاب در سبک نجومی کلاسیک',
}
rows=list(csv.reader(open(P,encoding='utf-8'),delimiter='\t'))
h=rows[0]; si=h.index('status'); ei=h.index('evidence'); done=[]
for r in rows[1:]:
    if r[0] in E and r[si] in ('NOT DONE','PARTIAL'): r[si],r[ei]=E[r[0]]; done.append(r[0])
    elif r[0] in UPD and UPD[r[0]] not in r[ei]: r[ei]=r[ei]+UPD[r[0]]
with open(P,'w',encoding='utf-8',newline='') as f: csv.writer(f,delimiter='\t',lineterminator='\n').writerows(rows)
c=collections.Counter(r[si] for r in rows[1:]); print('marked',done); print(dict(c))
