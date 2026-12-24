import os as _os; NJ_ROOT = _os.environ.get('NJ_ROOT') or _os.path.abspath(_os.path.join(_os.path.dirname(_os.path.abspath(__file__)), '../..'))
"""golden normalization cases for test/places (Kotlin must reproduce norm.py exactly)"""
import pickle, random
from norm import faKey, latKey, skelLat, skelFa
random.seed(7)
ir = pickle.load(open('work/ir_places.pkl','rb'))['places']; w = pickle.load(open('work/world_places.pkl','rb'))['places']
names = set()
for p in random.sample(ir, 3000): names.add(p['nameFa']); names.add(p['nameEn']); names.update(p['altFa'][:1])
for p in random.sample(w, 2000): names.add(p['nameEn']); names.add(p['nameFa'])
names |= {'حسين‌آباد', 'كرمانشاه', 'شهرِ کُرد', 'مَشهَدِ مُقَدَّس', 'ۀ', 'Shahr-e Kord', 'Hoseynābād', 'Ḩājjī', 'São Paulo', 'Kraków', 'Øresund', '۱۲۳ تهران'}
names.discard('')
with open(NJ_ROOT + '/test/places/golden_norm.tsv','w',encoding='utf-8') as f:
    for n in sorted(names):
        if '\t' in n or '\n' in n: continue
        f.write('\t'.join([n, faKey(n), latKey(n), skelLat(n), skelFa(n)])+'\n')
print(len(names))
