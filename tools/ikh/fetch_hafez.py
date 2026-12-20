import json,urllib.request,os,concurrent.futures as cf,time
cat=json.load(urllib.request.urlopen("https://api.ganjoor.net/api/ganjoor/cat/24",timeout=30))['cat']
ids=[p['id'] for p in cat['poems']]
def get(i):
    f=f"hafez_raw/{i}.json"
    if os.path.exists(f) and os.path.getsize(f)>100: return
    u=f"https://api.ganjoor.net/api/ganjoor/poem/{i}?catInfo=false&catPoems=false&rhymes=false&recitations=false&images=false&songs=false&comments=false&verseDetails=true&navigation=false&relatedpoems=false"
    for t in range(3):
        try:
            d=urllib.request.urlopen(u,timeout=30).read();open(f,'wb').write(d);return
        except Exception as e: time.sleep(2)
json.dump(ids,open("hafez_ids.json","w"))
with cf.ThreadPoolExecutor(8) as ex: list(ex.map(get,ids))
print(len(os.listdir("hafez_raw")))
