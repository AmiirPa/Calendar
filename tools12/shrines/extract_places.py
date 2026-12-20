import sys,osmium,json
from osmium.filter import TagFilter
out=[]
for f in sys.argv[2:]:
    for o in osmium.FileProcessor(f, osmium.osm.NODE).with_filter(TagFilter(*[('place',v) for v in ('city','town','village','hamlet','suburb','neighbourhood','quarter')])):
        t=o.tags; nm=t.get('name:fa') or t.get('name')
        if nm: out.append((round(o.location.lat,5),round(o.location.lon,5),t.get('place'),nm,t.get('name',''),t.get('name:en','')))
json.dump(out,open(sys.argv[1],'w'),ensure_ascii=False); print(len(out))
