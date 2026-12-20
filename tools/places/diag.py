import pickle,collections,random
from norm import *
d=pickle.load(open('work/ir_places.pkl','rb')); pl=d['places']; county=d['county']
apx=[p for p in pl if p['approx']]; un=[p for p in pl if p['sci'] is None]
def b(pop):
    if pop is None: return 'none'
    if pop<0: return '*<=3hh'
    if pop==0: return '0'
    if pop<100: return '<100'
    if pop<500: return '<500'
    return '>=500'
c1=collections.Counter(b(p['pop']) for p in apx); c2=collections.Counter(b(p['pop']) for p in pl if p['sci'] and not p['approx'])
print('approx',c1); print('located',c2)
print('unmatched src',collections.Counter(p['src'] for p in un), 'nofa',sum(1 for p in un if not p['nameFa']))
random.seed(1)
cty=random.choice([p['county'] for p in apx if p['pop'] and p['pop']>500])
print(county[cty]['name'])
print('APPROX:',[ (p['nameFa'],p['pop']) for p in apx if p['county']==cty][:40])
print('UNMATCHED:',[ (p['nameFa'],p['nameEn'],p['src']) for p in un if p['county']==cty][:40])
