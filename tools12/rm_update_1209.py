#!/usr/bin/env python3
import os as _os; NJ_ROOT = _os.environ.get('NJ_ROOT') or _os.path.abspath(_os.path.join(_os.path.dirname(_os.path.abspath(__file__)), '..'))
"""v12.0.9: marks REQUESTS_MASTER rows finished in 12.0.9 (status + evidence). Run ONLY after 12.0.9 is packaged. Keeps a backup."""
import csv, shutil, collections
N=NJ_ROOT; P=f'{N}/docs/REQUESTS_MASTER.tsv'; shutil.copy(P, f'{N}/removed_assets/REQUESTS_MASTER.pre1209.tsv')
V='؛ اعتبارسنجی docs/astro_val_1209.md (astronomy-engine 2.1.19 + NASA)؛ رندر JVM v12shots/v1209/'
X='12.0.9 feat9/Pages1209b.kt «اشتراک و خروجی» (share-studio) + app/Export12Android.kt'
E={
 'R0196':('DONE',f'12.0.9 feat9/Pages1209.kt «اختفا و اجتماع ماه» (Calc1209.occultations، توپوسنتریک، ستارگان درخشان منطقه‌البروج + عطارد تا نپتون، ۲ سال)؛ اختلاف لحظه‌ها ≤ ۴۱ ثانیه{V}'),
 'R0550':('DONE',f'12.0.9 feat9/Pages1209.kt «اجتماع ماه و ستارگان درخشان» (Calc1209.conjunctions)؛ ≤ ۸ ثانیه در ۶۷ اجتماع{V}'),
 'R0554':('DONE',f'12.0.9 feat9/Pages1209.kt «گذر عطارد و زهره» (Calc1209.transits، تماس ۱ تا ۴، ۱۸ گذر عطارد ۱۹۹۹–۲۱۲۵)؛ اوج‌ها هم‌دقیقه با NASA{V}'),
 'R0555':('DONE',f'12.0.9 feat9/Pages1209.kt «گذر عطارد و زهره» (۴ گذر زهره ۲۰۰۴/۲۰۱۲/۲۱۱۷/۲۱۲۵)؛ اوج‌ها هم‌دقیقه با NASA{V}'),
 'R0574':('DONE',f'12.0.9 feat9/Pages1209.kt «بیشترین ارتفاع ماه در هر ماه قمری» (Calc1209.moonMaxPerLunation، ۱۲ ماه قمری)؛ ≤ ۰٫۹″{V}'),
 'R0750':('DONE',f'12.0.9 feat9/Pages1209.kt «سرعت زاویه‌ای سیارات در یک سال» (نمودار + جدول امروز با رجعت)؛ ≤ ۱″ در روز{V}'),
 'R0748':('DONE',f'12.0.9 feat9/Pages1209.kt «مقابله با خورشید» (نمای از بالای منظومه + جدول مریخ تا نپتون){V}'),
 'R0582':('DONE',f'12.0.9 feat9/Pages1209.kt «مقایسه‌ی دو سال» (تحویل، طول چهار فصل، سال خورشیدی، ماه نو/کامل/ابرماه، تفاوت‌ها)؛ فصل‌ها ≤ ۲۹ ثانیه{V}'),
 'R1502':('DONE',f'12.0.9 feat9/Pages1209.kt «اجرام در شب» (ارتفاع ماه، ۵ سیاره و ۴ ستاره از غروب تا طلوع + بیشینه و سمت)؛ ≤ ۱۰″{V}'),
 'R0908':('DONE',f'{X}: «تصویر امروز» (۳ سبک، ۱۰۸۰×۱۹۲۰، تاریخ سه تقویم، مناسبت‌ها، طلوع/ظهر/غروب، ماه) → ACTION_SEND تصویر؛ رندر JVM v12shots/v1209/export/day_style*.png'),
 'R0909':('DONE',f'{X}: «عکس‌نوشته» (عکس گالری، متن تاریخ/مناسبت/اوقات، قلم وزیرمتن/نسخ، بولد، اندازه، جای متن، قاب ساده/طلایی دوخط، خط زر) — متن قرآن هنوز گزینه نیست؛ v12shots/v1209/export/photo_text.png'),
 'R0273':('PARTIAL',f'{X}: تصویر روز و PDF ماه (جدول، طلوع/ظهر/غروب، مناسبت‌ها؛ v12shots/v1209/export/pdf_p1..3.png). خروجی زایچه و جدول‌های دیگر هنوز نیست'),
 'R1419':('PARTIAL',f'{X}: PDF ماه (PdfDocument، ۳ صفحه‌ی A4)؛ برای صفحه‌های دیگر هنوز نیست'),
 'R0823':('DONE',f'{X}: «تعطیلات رسمی باقی‌مانده‌ی امسال» با CalendarContract.Events (رویداد تمام‌روز) در تقویم اصلی گوشی (همگام با گوگل)؛ WRITE_CALENDAR در مانیفست. روی گوشی تست نشده'),
 'R1632':('DONE',f'{X}: «قمر در عقرب سه ماه آینده» برجی/صورت فلکی با Reminders (بدون/۱۵/۶۰/۱۸۰ دقیقه قبل) در تقویم گوشی. روی گوشی تست نشده'),
 'R0052':('DONE','12.0.9 res/values-en/strings.xml app_name = «Nojum Calendar» (aapt2 link OK)'),
 'R0107':('DONE','12.0.9 آیکون برداری جدید (اسطرلاب، ۱۲ خط برج، هلال، ستاره) res/drawable/ic_nj_*.xml + adaptive + monochrome؛ tools12/icon1209.py؛ پیش‌نمایش v12shots/v1209/icon_all.png'),
 'R0937':('DONE','12.0.9 همان آیکون در دو نسخه‌ی شب (سرمه‌ای) و روز (کاغذی روشن) با حالت پویای روز/شب موجود (IconSwitcher)؛ v12shots/v1209/icon_all.png'),
 'R0868':('DONE','12.0.9 عدد روز روی آیکون: ۴ سبک (کلاسیک + ۳ اسطرلابی)، ارقام فارسی/لاتین، فونت وزیرمتن (خطوط حرف با fontTools)، لایه‌ی monochrome برای آیکون تم‌دار (رنگ پویا در اندروید ۱۳+)، ۹۳ activity-alias؛ v12shots/v1209/dayicons.png'),
 'R1398':('PARTIAL','12.0.9 ۳ سبک تازه + کلاسیک، ارقام فارسی/لاتین، فونت برنامه، رنگ پویا با آیکون تم‌دار؛ «مدل‌های بسیار زیاد/شخصی‌سازی کامل» نیست (آیکون لانچر فقط از منابع ساخته‌شده می‌آید)'),
 'R1588':('DONE','12.0.9 Screens.kt کاشی «شاخص توده‌ی بدن · قد، وزن و محدوده‌ی سالم»؛ «گیج گرافیکی» و «BMI و بدن» دیگر در src نیست'),
 'R0895':('DONE','12.0.9 انتخاب‌گر تاریخ: Screens.datePicker سال ۱ تا ۳۰۰۰ (پیش‌تر ۱۳۰۰–۱۵۰۰)، CleanHome.goTo شمسی/قمری ۱ تا ۳۰۰۰ و میلادی ۱ تا ۴۰۰۰ (پیش‌تر پنجره‌ی ۳۰۰ ساله)'),
}
rows=list(csv.reader(open(P,encoding='utf-8'),delimiter='\t'))
h=rows[0]; si=h.index('status'); ei=h.index('evidence'); done=[]
for r in rows[1:]:
    if r[0] in E and r[si] in ('NOT DONE','PARTIAL'): r[si],r[ei]=E[r[0]]; done.append(r[0])
with open(P,'w',encoding='utf-8',newline='') as f: csv.writer(f,delimiter='\t',lineterminator='\n').writerows(rows)
c=collections.Counter(r[si] for r in rows[1:]); print('marked',len(done),done); print(dict(c))
