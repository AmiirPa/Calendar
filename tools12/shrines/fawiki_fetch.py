import requests,json,time,sys
API='https://fa.wikipedia.org/w/api.php'; S=requests.Session(); S.headers['User-Agent']='Nojum/1.0 (offline data build)'
def get(**p):
    p.update(format='json',formatversion=2)
    for k in range(3):
        try: return S.get(API,params=p,timeout=30).json()
        except Exception as e: time.sleep(2)
roots=sys.argv[1:] or ['رده:امامزاده‌ها','رده:بقعه‌ها','رده:زیارتگاه‌های شیعه','رده:آرامگاه‌های ایران']
seen=set(); pages={}; todo=[(r,0) for r in roots]
while todo:
    c,d=todo.pop()
    if c in seen or d>4: continue
    seen.add(c); cont={}
    while True:
        j=get(action='query',list='categorymembers',cmtitle=c,cmlimit=500,cmtype='page|subcat',**cont)
        if not j or 'query' not in j: print('miss',c); break
        for m in j['query']['categorymembers']:
            if m['ns']==14: todo.append((m['title'],d+1))
            elif m['ns']==0: pages.setdefault(m['title'],c)
        if 'continue' in j: cont=j['continue']
        else: break
print('cats',len(seen),'pages',len(pages))
res={}; titles=list(pages)
for i in range(0,len(titles),50):
    j=get(action='query',titles='|'.join(titles[i:i+50]),prop='coordinates|pageprops',ppprop='wikibase_item',colimit=500,redirects=1)
    for p in j['query']['pages']:
        co=p.get('coordinates',[{}])[0]
        res[p['title']]=dict(cat=pages.get(p['title']),lat=co.get('lat'),lon=co.get('lon'),qid=p.get('pageprops',{}).get('wikibase_item'))
json.dump(dict(cats=sorted(seen),pages=res),open('raw/fawiki.json','w'),ensure_ascii=False,indent=0)
print(sum(1 for v in res.values() if v['lat']), 'with coords')
