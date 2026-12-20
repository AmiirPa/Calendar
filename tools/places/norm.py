"""Text normalization shared by the builder. The Kotlin reader (places/PlaceText.kt) implements the SAME rules
for queries; keep both in sync (test/places/PlacesTest.kt checks a golden list produced by this module).

faKey(s)   : Persian/Arabic-script search key. Unifies ی/ي/ى/ئ, ک/ك, ه/ة/ۀ, ا/آ/أ/إ, و/ؤ, removes diacritics,
             tatweel, hamza, ZWNJ, spaces and punctuation. Latin letters/digits pass through lowercased.
latKey(s)  : Latin key: accents stripped, lowercase, only [a-z0-9].
skelLat(s) : 'Finglish' consonant skeleton of a Latin string (vowels, y, v/w, word-final vowel+h dropped, q->gh, x->kh ...)
skelFa(s)  : the same skeleton computed from a Persian string; skelLat("Hoseynabad") == skelFa("حسین آباد") == "hsnbd".
"""
import unicodedata, re

FA_MAP = {}
for c in 'يىئۍېے': FA_MAP[c] = 'ی'
for c in 'كڪ': FA_MAP[c] = 'ک'
for c in 'ةۀە': FA_MAP[c] = 'ه'
for c in 'أإٱآ': FA_MAP[c] = 'ا'
FA_MAP['ؤ'] = 'و'
for i, c in enumerate('۰۱۲۳۴۵۶۷۸۹'): FA_MAP[c] = str(i)
for i, c in enumerate('٠١٢٣٤٥٦٧٨٩'): FA_MAP[c] = str(i)
DROP = set(chr(c) for c in range(0x064B, 0x0660)) | {'\u0670', '\u0640', '\u200c', '\u200d', '\u200e', '\u200f', 'ء', '\u0654', '\u0655'}
FA_LETTERS = 'ابپتثجچحخدذرزژسشصضطظعغفقکگلمنوهی'
FA_SET = set(FA_LETTERS)

def faNorm(s):
    """normalized text keeping single spaces between words"""
    out = []
    for ch in s:
        ch = FA_MAP.get(ch, ch)
        if ch in DROP: continue
        if ch in FA_SET or ('a' <= ch <= 'z') or ('0' <= ch <= '9'): out.append(ch)
        elif 'A' <= ch <= 'Z': out.append(ch.lower())
        else: out.append(' ')
    return re.sub(' +', ' ', ''.join(out)).strip()

def faKey(s):
    return faNorm(s).replace(' ', '')

def fixFa(s):
    """display fix: Arabic yeh/kaf -> Persian, trim, collapse spaces"""
    s = s.replace('ي', 'ی').replace('ى', 'ی').replace('ك', 'ک').replace('\u200f', '').strip()
    return re.sub(r'\s+', ' ', s)

SPECIAL = {'ı': 'i', 'ø': 'o', 'ß': 'ss', 'æ': 'ae', 'œ': 'oe', 'đ': 'd', 'ł': 'l', 'ð': 'd', 'þ': 'th', 'ħ': 'h'}

def latWords(s):
    s = unicodedata.normalize('NFKD', s.lower())
    out = []
    for ch in s:
        if unicodedata.combining(ch): continue
        ch = SPECIAL.get(ch, ch)
        out.append(ch if (('a' <= ch <= 'z') or ('0' <= ch <= '9')) or len(ch) > 1 else ' ')
    return [w for w in ''.join(out).split() if w]

def latKey(s):
    return ''.join(latWords(s))

VOW = set('aeiouy')

def _collapse(s):
    out = []
    for ch in s:
        if out and out[-1] == ch: continue
        out.append(ch)
    return ''.join(out)

def skelLat(s):
    res = []
    for w in latWords(s):
        if len(w) > 2 and w.endswith('h') and w[-2] in VOW: w = w[:-1]   # -eh / -ah final silent he
        w = w.replace('x', 'kh').replace('q', 'gh').replace('w', 'v').replace('dj', 'j').replace('ph', 'f')
        w = re.sub(r'c(?!h)', 'k', w)
        w = re.sub(r'g(?!h)', 'k', w)   # g/k merged (گ/ک often confused in spellings)
        w = ''.join(ch for ch in w if ch not in VOW and ch != 'v')
        res.append(w)
    return _collapse(''.join(res))

FA_SK = {'ب': 'b', 'پ': 'p', 'ت': 't', 'ث': 's', 'ج': 'j', 'چ': 'ch', 'ح': 'h', 'خ': 'kh', 'د': 'd', 'ذ': 'z', 'ر': 'r',
         'ز': 'z', 'ژ': 'zh', 'س': 's', 'ش': 'sh', 'ص': 's', 'ض': 'z', 'ط': 't', 'ظ': 'z', 'غ': 'gh', 'ف': 'f', 'ق': 'gh',
         'ک': 'k', 'گ': 'k', 'ل': 'l', 'م': 'm', 'ن': 'n', 'ه': 'h'}

def skelFa(s):
    res = []
    for w in faNorm(s).split(' '):
        if not w: continue
        if len(w) > 1 and w.endswith('ه'): w = w[:-1]
        res.append(''.join(FA_SK.get(ch, ch if ('0' <= ch <= '9' or 'a' <= ch <= 'z') else '') for ch in w))
    s = ''.join(res)
    s = ''.join(ch for ch in s if ch not in VOW and ch != 'v')   # latin letters embedded in fa names
    return _collapse(s)

def hasFa(s):
    return any('\u0600' <= ch <= '\u06ff' for ch in s)

# rough Persian -> Latin transliteration for display when no romanized name exists
TR = {'ا': 'a', 'آ': 'a', 'ب': 'b', 'پ': 'p', 'ت': 't', 'ث': 's', 'ج': 'j', 'چ': 'ch', 'ح': 'h', 'خ': 'kh', 'د': 'd',
      'ذ': 'z', 'ر': 'r', 'ز': 'z', 'ژ': 'zh', 'س': 's', 'ش': 'sh', 'ص': 's', 'ض': 'z', 'ط': 't', 'ظ': 'z', 'ع': "'",
      'غ': 'gh', 'ف': 'f', 'ق': 'gh', 'ک': 'k', 'گ': 'k', 'ل': 'l', 'م': 'm', 'ن': 'n', 'و': 'v', 'ه': 'h', 'ی': 'y'}

def translit(s):
    words = []
    for w in fixFa(s).replace('\u200c', ' ').split():
        out = []
        n = len(w)
        for i, ch in enumerate(w):
            prev = w[i - 1] if i else ''
            if ch == 'آ': out.append('a' if i else 'A'); continue
            if ch == 'ا': out.append('a'); continue
            if ch == 'و':
                if i == 0: out.append('v')
                elif prev == 'خ' and i + 1 < n and w[i + 1] == 'ا': pass  # خوا -> kha
                elif prev in 'اآو': out.append('v')
                else: out.append('u' if i + 1 < n and w[i + 1] not in 'اآویه' else ('o' if i == n - 1 else 'u'))
                continue
            if ch == 'ی':
                if i == 0 or prev in 'اآو' or (i + 1 < n and w[i + 1] in 'اآو'): out.append('y')
                else: out.append('i')
                continue
            if ch == 'ه' and i == n - 1 and n > 1: out.append('eh'); continue
            t = TR.get(ch)
            if t is None:
                if ch.isascii() and ch.isalnum(): out.append(ch)
                continue
            out.append(t)
        r = ''.join(out)
        if r.startswith("'"): r = 'a' + r[1:]
        r = r.replace("'", '')
        # Persian words never start with a consonant cluster: insert a short vowel
        dig = ('kh', 'sh', 'ch', 'zh', 'gh')
        first = 2 if r[:2] in dig else 1
        if len(r) > first and r[0] not in 'aeiouAEIOU' and r[first] not in 'aeiouy':
            r = r[:first] + 'a' + r[first:]
        if r: words.append(r[0].upper() + r[1:])
    return ' '.join(words)

if __name__ == '__main__':
    for a, b in [('Hoseynabad', 'حسین آباد'), ('Zamin Sukhteh', 'زمين سوخته'), ('Qom', 'قم'), ('Mashhad', 'مشهد'),
                 ("Esfahan", 'اصفهان'), ('Shahr-e Kord', 'شهرکرد'), ('Khvoy', 'خوی'), ('Tabriz', 'تبریز')]:
        print(a, skelLat(a), b, skelFa(b), faKey(b), translit(b))
