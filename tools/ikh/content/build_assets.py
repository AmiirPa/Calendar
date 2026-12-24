import os as _os; NJ_ROOT = _os.environ.get('NJ_ROOT') or _os.path.abspath(_os.path.join(_os.path.dirname(_os.path.abspath(__file__)), '../../..'))
import json,sys,re
sys.path.insert(0,'.')
import c_days,c_moon,c_natal_signs as ns,c_natal_houses as nh,c_aspects as ca,c_synth as cs,c_abjad as cab
OUT=NJ_ROOT + '/assets/ikh/'
def fix(o, arabic_ok=False):
    if isinstance(o,str): return o.replace('ي','ی').replace('ك','ک')
    if isinstance(o,list): return [fix(x) for x in o]
    if isinstance(o,dict): return {k:fix(v) for k,v in o.items()}
    return o
def dump(name,obj,keep_raw=False):
    if not keep_raw: obj=fix(obj)
    s=json.dumps(obj,ensure_ascii=False,separators=(',',':'))
    open(OUT+name,'w').write(s); print(name,len(s.encode()))
dump('days.json',c_days.build())
dump('moon.json',c_moon.build())
natal={"label":"تفسیر سنتی و نجوم احکامی — متن‌ها برای تأمل نوشته شده‌اند و جنبهٔ علمی ندارند.",
 "planetSign":ns.P_SIGN,"planetHouse":nh.P_HOUSE,"houseNames":nh.HOUSE_NAMES,"houseDomain":nh.HOUSE_DOMAIN,
 "asc":[{"sign":s,"text":t} for s,t in nh.ASC],
 "aspectTypes":{k:{"fa":v[0],"angle":v[1],"desc":v[2]} for k,v in ca.ASPECT_TYPES.items()},"aspects":ca.A,
 "signTraits":cs.SIGN_TRAITS,"signElem":cs.SIGN_ELEM,"signMode":cs.SIGN_MODE,"signRuler":cs.SIGN_RULER,
 "elementDom":cs.ELEMENT_DOM,"elementLack":cs.ELEMENT_LACK,"temperamentHealth":cs.TEMPERAMENT_HEALTH,"modeDom":cs.MODE_DOM,
 "mcCareer":cs.MC_CAREER,"spouse":cs.SPOUSE,"wealth":cs.WEALTH,"body":cs.BODY,"dominant":cs.DOMINANT,
 "tPlanet":{k:list(v) for k,v in cs.T_PLANET.items()},"nPoint":cs.N_POINT,"tNature":cs.T_NATURE,
 "jupHouse":cs.JUP_HOUSE,"satHouse":cs.SAT_HOUSE,"progMoonHouse":cs.PROG_MOON_HOUSE,
 "syn":cs.SYN,"elemCompat":cs.ELEM_COMPAT,
 "moonHouseDaily":cs.MOON_HOUSE_DAILY,"planetHouseVerb":cs.PLANET_HOUSE_VERB,"phases":cs.PHASES}
# sanity
for p,l in ns.P_SIGN.items(): assert len(l)==12,p
for p,l in nh.P_HOUSE.items(): assert len(l)==12,p
assert len(ca.A)==45, len(ca.A)
dump('natal.json',natal)
dump('abjad.json',cab.build())
# count words
tot=0
for f in ['days.json','moon.json','natal.json','abjad.json']:
    s=open(OUT+f).read(); w=len(re.findall(r'[\u0600-\u06FF\u200c]+',s)); tot+=w; print(f,'persian words~',w)
print('total words',tot)
