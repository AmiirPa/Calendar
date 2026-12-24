#!/usr/bin/env python3
import os as _os; NJ_ROOT = _os.environ.get('NJ_ROOT') or _os.path.abspath(_os.path.join(_os.path.dirname(_os.path.abspath(__file__)), '..'))
"""v12.0.8: marks REQUESTS_MASTER rows finished by feat9/Pages1207.kt (status + evidence). Run ONLY after these jars are packaged. Keeps a backup."""
import csv, shutil, collections
N=NJ_ROOT; P=f'{N}/docs/REQUESTS_MASTER.tsv'; shutil.copy(P, f'{N}/removed_assets/REQUESTS_MASTER.pre1208.tsv')
S='12.0.8 feat9/Pages1207.kt SunEarthYear «خورشید و زمین در یک سال»'
M='12.0.8 feat9/Pages1207.kt MoonPlanetsYear «ماه و سیارات در یک سال»'
X='؛ مقایسه با astronomy-engine در V1203_HANDOFF.md (UPDATE nojum-v1207 run)؛ رندر JVM v12shots/v1208/'
E={
 'R0496':('DONE',f'{S} «ورود خورشید به برج‌ها» (Transits.signIngresses، طول ظاهری)؛ حمل ۱۴۰۵ = 2026-03-20 14:45 UTC{X}sey1.png'),
 'R0568':('DONE',f'{S} «ورود خورشید به برج‌ها» با نام برج‌های سنتی (حمل…حوت){X}sey1.png'),
 'R0516':('DONE',f'{S} «طول روز در طول سال» (RiseSet.of هر روز){X}sey2.png'),
 'R0500':('DONE',f'{S} «برابری روز و شب» (روزی که طول روز ≈ ۱۲ ساعت){X}sey2.png'),
 'R1519':('DONE',f'{S} «ارتفاع خورشید هنگام ظهر در طول سال» + مسیر چهار فصل در sunmoon-charts{X}sey3.png'),
 'R0518':('DONE',f'{S} «تابش عمودی و عبور از سمت‌الرأس» (تاریخ‌ها یا «هرگز» بیرون از مدارها){X}sey3.png'),
 'R0519':('DONE',f'{S} «تابش عمود امروز» = عرض نقطه‌ی زیرخورشیدی (میل ظهر){X}sey3.png'),
 'R1520':('DONE',f'{S} «آنالما» (جای خورشید ساعت ۱۲:۰۰ رسمی هر روز){X}sey3.png'),
 'R0575':('DONE',f'{S} «حضیض و اوج مداری زمین»؛ اختلاف زمان با مرجع ≤ ۳۰ دقیقه (کمینه‌ی پهن){X}sey4.png'),
 'R0573':('DONE',f'{S} «تابش روزانه‌ی خورشید بالای جو» (S₀=1361 W/m² Kopp & Lean 2011){X}sey4.png'),
 'R0538':('DONE',f'{M} «گذر از نصف‌النهار» (RiseSet.transits){X}mpy1.png'),
 'R0539':('DONE',f'{M} «مدت حضور بالای افق» (بازه‌ی طلوع تا غروب شامل گذر){X}mpy1.png'),
 'R0533':('DONE',f'{M} «حضیض و اوج ماه در شش ماه آینده» (اوج‌ها){X}mpy1.png'),
 'R0534':('DONE',f'{M} «حضیض و اوج ماه در شش ماه آینده» (حضیض‌ها){X}mpy1.png'),
 'R1506':('DONE',f'{M} «روشنایی ماه در ۳۰ روز آینده» (Lunar.info هر ۳ ساعت){X}mpy2.png'),
 'R0557':('DONE',f'{M} «بیشترین کشیدگی عطارد و زهره» (۲ سال، شرقی/غربی){X}mpy3.png'),
 'R1503':('DONE',f'{M} «قدر ظاهری سیارات در یک سال» (Meeus ۴۱؛ عطارد/زهره زیر ۱۰° کشیدگی حذف){X}mpy3.png'),
 'R1504':('DONE',f'{M} «قطر ظاهری سیارات در یک سال»{X}mpy4.png'),
 'R1505':('DONE',f'{M} «فاصله‌ی سیارات از زمین» + «فاصله‌ی سیارات از خورشید (شعاع مداری)» (VSOP87 r){X}mpy4.png, mpy5.png'),
}
rows=list(csv.reader(open(P,encoding='utf-8'),delimiter='\t'))
h=rows[0]; si=h.index('status'); ei=h.index('evidence'); done=[]
for r in rows[1:]:
    if r[0] in E and r[si] in ('NOT DONE','PARTIAL'): r[si],r[ei]=E[r[0]]; done.append(r[0])
with open(P,'w',encoding='utf-8',newline='') as f: csv.writer(f,delimiter='\t',lineterminator='\n').writerows(rows)
c=collections.Counter(r[si] for r in rows[1:]); print('marked',done); print(dict(c))
