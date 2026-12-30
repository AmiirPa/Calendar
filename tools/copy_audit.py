import os as _os
NJ_ROOT = _os.environ.get('NJ_ROOT') or _os.path.abspath(_os.path.join(_os.path.dirname(_os.path.abspath(__file__)), '..'))
"""Persian copy audit over every Kotlin string literal and res/values strings (v11).
Usage: python3 tools/copy_audit.py [--apply]
Rules are explicit (old -> new); each change is logged to docs/copy_changes.tsv and summarised in docs/copy_glossary.md.
Literals that contain Arabic diacritics (Quran / supplications) are never touched."""
import re, sys, os, glob, collections
N = NJ_ROOT + ''
APPLY = '--apply' in sys.argv
FA = '\u0600-\u06FF'
HARAKAT = re.compile('[\u064B-\u0652\u0670]')

# whole-phrase replacements (exact substrings inside a literal), most specific first
PHRASES = [
    ('BMI و بدن', 'شاخص توده‌ی بدن'), ('گیج گرافیکی', 'نمودار عقربه‌ای'),
    ('نوتیفیکیشن', 'اعلان'), ('نوتیفیکیشن‌ها', 'اعلان‌ها'), ('آپدیت', 'به‌روزرسانی'), ('اپلیکیشن', 'برنامه'),
    ('کلیک کنید', 'بزنید'), ('کلیک کن', 'بزن'), ('دیتابیس', 'پایگاه داده'), ('دیتا', 'داده'),
    ('سیو شد', 'ذخیره شد'), ('ریست', 'بازنشانی'), ('ریستارت', 'راه‌اندازی دوباره'), ('بک‌آپ', 'پشتیبان'), ('بکاپ', 'پشتیبان'),
    ('لوکیشن', 'مکان'), ('پرمیشن', 'مجوز'), ('دانلود شد', 'بارگیری شد'), ('اینترنت آفلاین', 'بدون اینترنت'),
    ('تنظیمات های', 'تنظیمات'), ('سایز', 'اندازه'), ('فونت سایز', 'اندازه‌ی قلم'), ('رنگ بندی', 'رنگ‌بندی'),
    ('بروزرسانی', 'به‌روزرسانی'), ('بروز رسانی', 'به‌روزرسانی'), ('به روز رسانی', 'به‌روزرسانی'),
    ('دقیقه ها', 'دقیقه‌ها'), ('ساعت ها', 'ساعت‌ها'), ('روز ها', 'روزها'), ('ماه ها', 'ماه‌ها'), ('سال ها', 'سال‌ها'),
    ('اذان ها', 'اذان‌ها'), ('صفحه ها', 'صفحه‌ها'), ('ویجت', 'ابزارک'), ('ویجت‌ها', 'ابزارک‌ها'),
    (' ،', '،'), (' ؟', '؟'), (' .', '.'),
]
PH_EXCLUDE = {'ریست': re.compile(r'ریست[^\s]'), 'سایز': re.compile(r'[^\s]سایز')}   # e.g. «فریست», «کریستال»
# regex rules: (name, pattern, replacement)
RULES = [
    ('Arabic yeh → Persian yeh', re.compile('ي'), 'ی'),
    ('Arabic kaf → Persian kaf', re.compile('ك'), 'ک'),
    ('ZWNJ after می/نمی', re.compile(r'(?<![' + FA + r'])(ن?می) (?=[' + FA + r']{2,})'), '\\1\u200c'),
    ('ZWNJ before ها/های/هایی', re.compile(r'([' + FA + r'])(?<!ا) (ها|های|هایی)(?![' + FA + r'])'), '\\1\u200c\\2'),
]
LIT = re.compile(r'"((?:[^"\\\n]|\\.)*)"')
changes = []
files = sorted(glob.glob(N + '/src/main/java/ir/nojum/calendar/**/*.kt', recursive=True)) + sorted(glob.glob(N + '/res/values*/*.xml'))
nlit = 0; nfa = 0
for fn in files:
    src = open(fn, encoding='utf-8').read()
    def fix(m):
        global nlit, nfa
        s = m.group(1); nlit += 1
        if not re.search('[' + FA + ']', s) or HARAKAT.search(s): return m.group(0)
        nfa += 1
        new = s
        for old, rep in PHRASES:
            if old in new and not (old in PH_EXCLUDE and PH_EXCLUDE[old].search(new)):
                if old.strip() in ('،', '؟', '.') and old.startswith(' '):
                    new2 = new.replace(old, rep)
                else:
                    new2 = new.replace(old, rep)
                if new2 != new: changes.append((os.path.relpath(fn, N), 'phrase: ' + old.strip(), new, new2)); new = new2
        arabic = bool(re.search('[ةأإىؤ]', new)) or new.startswith('ال') or '/astro/' in fn or fn.endswith('CalText.kt')
        for name, pat, rep in RULES:
            if arabic and name.startswith('Arabic'): continue
            new2 = pat.sub(rep, new)
            if new2 != new: changes.append((os.path.relpath(fn, N), name, new, new2)); new = new2
        return '"' + new + '"'
    out = LIT.sub(fix, src) if fn.endswith('.kt') else re.sub(r'>([^<]*)<', lambda m: '>' + LIT.sub(fix, '"' + m.group(1) + '"')[1:-1] + '<', src)
    if APPLY and out != src: open(fn, 'w', encoding='utf-8').write(out)
os.makedirs(N + '/docs', exist_ok=True)
with open(N + '/docs/copy_changes.tsv', 'w', encoding='utf-8') as w:
    w.write('file\trule\told\tnew\n')
    for c in changes: w.write('\t'.join(x.replace('\t', ' ') for x in c) + '\n')
cnt = collections.Counter(c[1] for c in changes)
print('literals', nlit, 'persian literals', nfa, 'changes', len(changes), 'applied' if APPLY else '(dry run)')
for k, v in cnt.most_common(): print('  %4d  %s' % (v, k))
