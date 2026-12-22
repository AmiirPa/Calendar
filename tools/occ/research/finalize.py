import sys,re,os; HERE=os.path.dirname(os.path.abspath(__file__)); sys.path.insert(0,HERE)
from norm import dup
import official,religious,ancient,intl,astro,extras
CATS=[('official',official.R),('religious',religious.R+[r for r in extras.R if r[4]!='نجوم و فضا']),('ancient',ancient.R),('intl',intl.R),('astro',astro.R+[r for r in extras.R if r[4]=='نجوم و فضا'])]
FORCE_KEEP={('gregorian',5,5,'روز جهانی بهداشت دست'),('hijri',5,25,'درگذشت معاویة بن یزید (۶۴ ه‍.ق)'),('hijri',12,26,'ضربت خوردن عمر بن خطاب (۲۳ ه‍.ق)')}
FORCE_DROP_SUB=[('jalali',5,15,'هیروشیما'),('hijri',9,12,'عقد اخوت'),('hijri',10,15,'غزوه احد'),('hijri',3,4,'غار ثور'),('hijri',3,10,'عبدالمطلب'),
 ('hijri',6,15,'زبیر'),('hijri',8,2,'روزه ماه رمضان'),('hijri',1,12,'صفی‌الدین'),('hijri',1,15,'غزوه خیبر'),('hijri',2,9,'صفین'),('hijri',3,22,'بنی‌نضیر'),
 ('hijri',5,9,'شهید اول'),('hijri',5,19,'الغ‌بیگ'),('hijri',6,25,'فخرالمحققین'),('hijri',8,19,'بنی‌مصطلق'),('hijri',11,5,'پایه‌های کعبه'),('hijri',12,18,'محقق کرکی'),
 ('jalali',9,9,'آذرجشن'),('jalali',10,1,'خرم‌روز'),('gregorian',3,14,'اینشتین'),('gregorian',1,31,'اکسپلورر'),('hijri',1,21,'علامه حلی'),('hijri',9,29,'علامه حلی'),('hijri',10,1,'فخر رازی'),('hijri',12,18,'کشته شدن عثمان'),('gregorian',12,14,'مارینر ۲'),('jalali',1,2,'روز جهانی آب'),('jalali',1,3,'روز جهانی هواشناسی'),('jalali',1,16,'کودک فلسطینی'),('jalali',7,5,'جهانگردی'),('jalali',7,8,'روز جهانی'),('jalali',7,17,'روز جهانی پست'),('jalali',9,16,'هواپیمایی'),('jalali',11,6,'گمرک'),('jalali',7,9,'قالیشویان')]
VAR={('hijri',3,23,'سید مرتضی'):'در داده‌های موجود برنامه ۲۵ ربیع‌الاول آمده؛ توضیح المقاصد ۲۳ ربیع‌الاول',
 ('hijri',6,23,'محقق حلی'):'در داده‌های موجود برنامه ۱۳ جمادی‌الثانی آمده؛ توضیح المقاصد ۲۳ جمادی‌الثانی',
 ('hijri',11,14,'حلاج'):'در داده‌های موجود برنامه ۲۴ ذی‌القعده آمده؛ توضیح المقاصد ۱۴ ذی‌القعده',
 ('hijri',9,19,'قطب‌الدین شیرازی'):'در داده‌های موجود برنامه ۱۷ و ۲۴ رمضان آمده؛ توضیح المقاصد ۱۹ رمضان',
 ('hijri',10,14,'ابن مقله'):'در داده‌های موجود برنامه ۱۰ شوال آمده؛ توضیح المقاصد ۱۴ شوال',
 ('hijri',12,26,'ضربت خوردن عمر'):'در داده‌های موجود برنامه «مرگ عمر بن خطاب» در ۲۶ ذی‌الحجه آمده',
 ('hijri',12,29,'درگذشت عمر بن خطاب'):'در داده‌های موجود برنامه مرگ او در ۲۶ ذی‌الحجه آمده',
 ('jalali',11,20,'چهارمحال'):'در داده‌های موجود برنامه «روز چهارمحال و بختیاری» در ۱ بهمن (events.json) و ۳۱ اردیبهشت (occ_extra) آمده؛ ضمیمه تقویم رسمی ۱۴۰۵ و ۱۴۰۶ هر دو ۲۰ بهمن دارند',
 ('hijri',3,23,'روز قم'):'همزمان با سالروز ورود حضرت معصومه(س) به قم که در داده‌های برنامه هست؛ عنوان «روز قم» در داده‌ها نبود',
 ('hijri',9,21,'اسراء'):'در داده‌های موجود برنامه معراج در ۱۷ رمضان آمده'}
def hit(rule,r): return r[0]==rule[0] and r[1]==rule[1] and r[2]==rule[2] and rule[3] in r[3]
out=[];log=[]
for cname,R in CATS:
    for r in R:
        r=list(r)
        s,mt=dup(r[0],r[1],r[2],r[3])
        forced_drop=any(hit(x,r) for x in FORCE_DROP_SUB)
        forced_keep=(r[0],r[1],r[2],r[3]) in FORCE_KEEP
        if (s>=0.6 and not forced_keep) or forced_drop:
            log.append((cname,r,s,mt)); continue
        for k,v in VAR.items():
            if hit(k,r):
                r[7]='high' if 'روز قم' in r[3] else 'variant'; r[8]=(r[8]+'؛ ' if r[8] else '')+v
        out.append((cname,r))
# internal dedupe
seen=set();final=[]
from norm import norm
for c,r in out:
    k=(r[0],r[1],r[2],norm(r[3]))
    if k in seen: continue
    seen.add(k); final.append((c,r))
order={'jalali':0,'hijri':1,'gregorian':2}
catorder={'official':1,'religious':2,'ancient':3,'intl':5,'astro':6}
final.sort(key=lambda x:(catorder[x[0]],order[x[1][0]],x[1][1],x[1][2]))
bad=[r for c,r in final if any('\u0631\u0648\u0632\u06af\u0627\u0631' in str(f) for f in r)]
assert not bad, bad
with open(HERE+'/occ_research.tsv','w') as f:
    f.write('date_type\tmonth\tday\ttitle_fa\tcategory\tsource_name\tsource_detail\tconfidence\tnotes\n')
    for c,r in final:
        f.write('\t'.join(str(x).replace('\t',' ').replace('\n',' ') for x in r)+'\n')
with open(HERE+'/dedupe_log.tsv','w') as f:
    for c,r,s,mt in log: f.write(f'{c}\t{r[0]}\t{r[1]}\t{r[2]}\t{r[3]}\t{s:.2f}\t{mt}\n')
import collections
print(len(final),len(log),collections.Counter(c for c,r in final),collections.Counter(r[7] for c,r in final))
