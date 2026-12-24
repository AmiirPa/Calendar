#!/usr/bin/env python3
import os as _os; NJ_ROOT = _os.environ.get('NJ_ROOT') or _os.path.abspath(_os.path.join(_os.path.dirname(_os.path.abspath(__file__)), '..'))
"""v12.0.6 item 1: compares the app's positions (test/v12/PlanetVal.kt output) with JPL Horizons and astronomy-engine 2.x."""
import math, sys, re, datetime, astronomy
N=NJ_ROOT; rows=[l.rstrip('\n').split('\t') for l in open(sys.argv[1]) if l.strip()]
def sep(r1,d1,r2,d2):
    r1,d1,r2,d2=map(math.radians,(r1,d1,r2,d2))
    c=math.sin(d1)*math.sin(d2)+math.cos(d1)*math.cos(d2)*math.cos(r1-r2); return math.degrees(math.acos(max(-1,min(1,c))))*3600
H={}
for b in (10,301,199,299,499,599,699,799,899):
    t=open(f'{N}/docs/sources/horizons/h_{b}.txt').read(); blk=t[t.index('$$SOE')+5:t.index('$$EOE')]
    for l in blk.strip().split('\n'):
        p=l.split(); dt=datetime.datetime.strptime(p[0]+' '+p[1],'%Y-%b-%d %H:%M:%S.%f')
        jd=2440587.5+(dt-datetime.datetime(1970,1,1)).total_seconds()/86400
        H[(b,round(jd,3))]=(float(p[2]),float(p[3]))
names={10:'خورشید Sun',301:'ماه Moon',199:'عطارد Mercury',299:'زهره Venus',499:'مریخ Mars',599:'مشتری Jupiter',699:'زحل Saturn',799:'اورانوس Uranus',899:'نپتون Neptune'}
out=[]; bodymax={}
out.append('| جرم | JD (UT) | RA app (اپ) ° | Dec app (اپ) ° | RA Horizons ° | Dec Horizons ° | خطا (″) |'); out.append('|---|---|---|---|---|---|---|')
for r in rows:
    if r[0]!='BODY': continue
    b=int(r[1]); jd=float(r[2]); ra=float(r[3]); de=float(r[4]); hr,hd=H[(b,round(jd,3))]
    e=sep(ra,de,hr,hd); bodymax[b]=max(bodymax.get(b,0),e)
    out.append(f'| {names[b]} | {jd} | {ra:.5f} | {de:.5f} | {hr:.5f} | {hd:.5f} | {e:.2f} |')
summ=['| جرم | بیشترین خطا در ۶ تاریخ (″) |','|---|---|']+[f'| {names[b]} | {bodymax[b]:.2f} |' for b in bodymax]
# stars vs astronomy-engine (geocentric, true equator & equinox of date, with aberration)
st=['| ستاره | JD | RA app (اپ) | Dec app (اپ) | RA astronomy-engine | Dec astronomy-engine | خطا (″) |','|---|---|---|---|---|---|---|']; smax=0
for r in rows:
    if r[0]!='STAR': continue
    hip,name,jd,r0,d0,ra,de=r[1],r[2],float(r[3]),float(r[4]),float(r[5]),float(r[6]),float(r[7])
    astronomy.DefineStar(astronomy.Body.Star1, r0/15.0, d0, 1000.0)
    t=astronomy.Time(jd-2451545.0)
    eq=astronomy.Equator(astronomy.Body.Star1,t,astronomy.Observer(0,0,-6378137),True,True)
    e=sep(ra,de,eq.ra*15,eq.dec); smax=max(smax,e)
    st.append(f'| {name} (HIP {hip}) | {jd} | {ra:.5f} | {de:.5f} | {eq.ra*15:.5f} | {eq.dec:.5f} | {e:.2f} |')
# horizontal (Tehran) with refraction vs astronomy-engine Horizon(refraction='normal')
obs=astronomy.Observer(35.6892,51.389,1190.0); hz=['| جرم/ستاره | زمان UTC | ارتفاع اپ ° | ارتفاع astronomy-engine ° | سمت اپ ° | سمت astronomy-engine ° | Δارتفاع (″) | Δسمت×cos(ارتفاع) (″) |','|---|---|---|---|---|---|---|---|']; hmax=0
B={'SUN':astronomy.Body.Sun,'MOON':astronomy.Body.Moon,'VENUS':astronomy.Body.Venus,'JUPITER':astronomy.Body.Jupiter}
for r in rows:
    if r[0] not in ('HOR','SHOR'): continue
    ms=int(r[2]); az=float(r[3]); alt=float(r[4]); t=astronomy.Time((ms/86400000.0+2440587.5)-2451545.0)
    if r[0]=='HOR': body=B[r[1]]
    else:
        jdo=ms/86400000.0+2440587.5; s=min([x for x in rows if x[0]=='STAR' and x[2]==r[1]], key=lambda x: abs(float(x[3])-jdo)); astronomy.DefineStar(astronomy.Body.Star2,float(s[4])/15,float(s[5]),1000.0); body=astronomy.Body.Star2
    eq=astronomy.Equator(body,t,obs,True,True); h=astronomy.Horizon(t,obs,eq.ra,eq.dec,astronomy.Refraction.Normal)
    if alt < -1: continue
    da=(alt-h.altitude)*3600; dz=((az-h.azimuth+540)%360-180)*3600*math.cos(math.radians(alt)); hmax=max(hmax,abs(da),abs(dz))
    hz.append(f'| {r[1]} | {datetime.datetime.fromtimestamp(ms/1000, datetime.timezone.utc):%Y-%m-%d %H:%M} | {alt:.4f} | {h.altitude:.4f} | {az:.4f} | {h.azimuth:.4f} | {da:.1f} | {dz:.1f} |')
rf=['| ارتفاع حقیقی ° | شکست اپ (Sæmundsson، ′) | astronomy-engine normal (′) |','|---|---|---|']
for r in rows:
    if r[0]!='REFR': continue
    a=float(r[1]); rf.append(f'| {a:g} | {float(r[2])*60:.2f} | {astronomy.RefractionAngle(astronomy.Refraction.Normal,a)*60:.2f} |')
md=f'''# اعتبارسنجی دقت افلاک‌نما (v12.0.6، مورد ۱ از NEXT_BATCH)

فقط محاسبه‌ی JVM؛ روی گوشی آزموده نشده. خروجی خام اپ: `docs/planetarium_validation_raw.tsv` (از `test/v12/PlanetVal.kt` روی همان ماژول astro که در APK است).
مقایسه: `tools12/planet_val.py`.

## زنجیره‌ی محاسبه در اپ
- سیارات/خورشید: VSOP87D + تصحیح FK5، زمان نوری، ابیراهی سالانه (Meeus 23.2)، رقص محوری IAU 1980 (۶۳ جمله)، تقدیم IAU 1976. ماه: ELP-MPP02.
- ستارگان (جدید در 12.0.6، `astro/Apparent.kt`): J2000 + حرکت خاص → تقدیم IAU 1976 → رقص محوری (ماتریس R1(−ε)·R3(−Δψ)·R1(ε₀)) → ابیراهی سالانه (برداری، سرعت زمین از VSOP87) → شکست جو (Sæmundsson، ۱۰۱۰ میلی‌بار، ۱۰°C) در مختصات افقی. افلاک‌نما اکنون هر روز مکان ظاهری را از نو حساب می‌کند (پیش‌تر مکان میانگین، هر ۳۰ روز، بی‌رقص محوری، بی‌ابیراهی و بی‌شکست برای ستارگان).
- خورشید/ماه/سیارات در افلاک‌نما: مکان مرکزسطحی (اختلاف منظر) + شکست جو (RiseSet.horizontal).
- اعمال‌نشده: انحراف نور به‌دست گرانش خورشید (< ۰٫۰۲″ جز نزدیک خورشید)، اختلاف منظر سالانه‌ی ستارگان (< ۰٫۸″).

## ۱) خورشید، ماه و سیارات در برابر JPL Horizons
مرجع: JPL Horizons API، EPHEM_TYPE=OBSERVER، CENTER=500@399 (مرکز زمین)، QUANTITIES=2 (RA/Dec ظاهری، بی‌هوا)، فایل‌های خام `docs/sources/horizons/h_*.txt` (`tools12/horizons_fetch.sh`، دریافت 2026-11-21).
تاریخ‌ها (UT): 1980-05-10 00:00، 2000-01-01 12:00، 2010-06-15 00:00، 2020-12-21 18:00، 2026-11-21 00:00، 2035-03-02 06:00.

{chr(10).join(summ)}

<details><summary>جدول کامل</summary>

{chr(10).join(out)}

</details>

## ۲) ستارگان (مکان ظاهری) در برابر astronomy-engine {astronomy.__version__ if hasattr(astronomy,'__version__') else '2.x'}
مرجع: `astronomy.Equator(Star, t, ofdate=True, aberration=True)` با همان مختصات J2000+حرکت خاص کاتالوگ اپ (مقایسه‌ی زنجیره‌ی تقدیم/رقص/ابیراهی، نه خود کاتالوگ). بیشترین خطا: **{smax:.2f}″**.

{chr(10).join(st)}

## ۳) ارتفاع/سمت با شکست جو، تهران (۳۵٫۶۸۹۲° ش، ۵۱٫۳۸۹۰° خ، ۱۱۹۰ م) در برابر astronomy-engine (Refraction.Normal)
بیشترین اختلاف: **{hmax:.1f}″** (بخش عمده‌ی اختلاف نزدیک افق از تفاوت دو فرمول شکست است: اپ Sæmundsson با ۱۰۱۰ mbar/۱۰°C، astronomy-engine فرمول خودش).

{chr(10).join(hz)}

## ۴) شکست جو
{chr(10).join(rf)}
'''
open(f'{N}/docs/planetarium_validation.md','w').write(md); print('bodies',{names[b]:round(v,2) for b,v in bodymax.items()},'stars',round(smax,2),'hor',round(hmax,1))
