R=[]
G='gregorian'
UN='یونسکو، فهرست روزهای بین‌المللی'; UU='https://www.unesco.org/en/days/list'
WH='سازمان جهانی بهداشت، روزها و هفته‌های جهانی سلامت'; WU='https://www.who.int/campaigns'
CU='بین‌المللی › یونسکو'; CW='بین‌المللی › سازمان جهانی بهداشت'; CO='بین‌المللی › سایر نهادها'
def a(m,d,t,cat,src,det,conf='high',note=''): R.append((G,m,d,t,cat,src,det,conf,note))
for m,d,t,en in [(1,14,'روز جهانی منطق','World Logic Day'),(1,24,'روز جهانی فرهنگ آفریقا و آفریقایی‌تباران','World Day for African and Afrodescendant Culture'),
 (1,25,'روز بین‌المللی زنان در چندجانبه‌گرایی','International Day of Women in Multilateralism'),(3,19,'روز بین‌المللی یادگیری دیجیتال','International Day for Digital Learning'),
 (5,5,'روز میراث جهانی آفریقا','African World Heritage Day'),(5,20,'روز جهانی اندازه‌شناسی (مترولوژی)','World Metrology Day'),
 (8,21,'روز بین‌المللی میراث فرهنگی زیر آب','International Day for Underwater Cultural Heritage'),(9,13,'روز بین‌المللی غارها و کارست','International Day for Caves and Karst'),
 (9,20,'روز بین‌المللی ورزش دانشگاهی','International Day of University Sport'),(10,6,'روز بین‌المللی زمین‌تنوعی','International Geodiversity Day'),
 (10,29,'روز جهانی برنامه‌نویسی (کدنویسی)','World Coding Day'),(11,3,'روز بین‌المللی ذخیره‌گاه‌های زیست‌کره','International Day for Biosphere Reserves'),
 (11,5,'روز جهانی زبان رومانی','World Day of Romani Language'),(11,14,'روز بین‌المللی مبارزه با قاچاق اموال فرهنگی','International Day against Illicit Trafficking in Cultural Property'),
 (11,18,'روز بین‌المللی هنر اسلامی','International Day of Islamic Art'),(11,26,'روز جهانی درخت زیتون','World Olive Tree Day'),
 (11,27,'روز بین‌المللی مشارکت در علم برای توسعه پایدار','International Day of Engagement in Science for Sustainable Development'),(12,2,'روز جهانی آینده‌ها','World Futures Day')]:
    a(m,d,t,CU,UN,UU+' («'+en+'»)')
for m,d,t,en,n in [(1,30,'روز جهانی بیماری‌های گرمسیری مغفول','World Neglected Tropical Diseases Day',''),
 (1,30,'روز جهانی جذام','World Leprosy Day','صفحه سازمان جهانی بهداشت (https://www.who.int/campaigns/world-leprosy-day) می‌گوید این روز هر سال در آخرین یکشنبه ژانویه برگزار می‌شود؛ ۳۰ ژانویه تاریخ درج‌شده در فهرست است'),
 (11,15,'روز جهانی نوزادان نارس','World Prematurity Day',''),(11,17,'روز جهانی حذف سرطان دهانه رحم','World Cervical Cancer Elimination Day',''),
 (5,5,'روز جهانی بهداشت دست','World Hand Hygiene Day',''),
 (4,24,'آغاز هفته جهانی ایمن‌سازی (۲۴ تا ۳۰ آوریل)','World Immunization Week',''),
 (11,18,'آغاز هفته جهانی آگاهی از مقاومت ضدمیکروبی (۱۸ تا ۲۴ نوامبر)','World AMR Awareness Week',''),
 (8,1,'آغاز هفته جهانی شیردهی (۱ تا ۷ اوت)','World Breastfeeding Week','تقویم رسمی ایران «روز جهانی شیر مادر» را ۱۰ مرداد (۱ اوت) دارد'),
 (10,20,'آغاز هفته بین‌المللی اقدام برای پیشگیری از مسمومیت با سرب (۲۰ تا ۲۶ اکتبر)','International lead poisoning prevention week of action','تاریخ مطابق صفحه سازمان جهانی بهداشت در زمان بازدید'),
 (11,25,'آغاز ۱۶ روز کنشگری علیه خشونت مبتنی بر جنسیت (۲۵ نوامبر تا ۱۰ دسامبر)','16 Days of Activism against Gender-Based Violence','')]:
    a(m,d,t,CW,WH,WU+' («'+en+'»)','high',n)
a(4,26,'روز جهانی مالکیت فکری',CO,'سازمان جهانی مالکیت فکری (WIPO)','https://www.wipo.int/en/web/ipday («April 26 – the day on which the WIPO Convention came into force in 1970»)')
a(5,12,'روز بین‌المللی سلامت گیاهان',CO,'سازمان خواربار و کشاورزی ملل متحد (فائو)','https://www.fao.org/plant-health-day/en')
a(12,5,'روز جهانی خاک',CO,'سازمان خواربار و کشاورزی ملل متحد (فائو)','https://www.fao.org/world-soil-day/en/')
a(9,29,'روز بین‌المللی آگاهی از اتلاف و هدررفت غذا',CO,'سازمان خواربار و کشاورزی ملل متحد (فائو)','https://www.fao.org/platform-food-loss-waste/flw-events/international-day-food-loss-and-waste/en')
