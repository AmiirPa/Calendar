import osmium, collections, sys
pc=collections.Counter(); al=collections.Counter(); fa=collections.Counter(); ways=collections.Counter()
class H(osmium.SimpleHandler):
    def node(self,n):
        p=n.tags.get('place')
        if p:
            pc[p]+=1
            if 'name:fa' in n.tags: fa[p]+=1
    def way(self,w):
        p=w.tags.get('place')
        if p: ways[p]+=1
    def relation(self,r):
        if r.tags.get('boundary')=='administrative':
            al[r.tags.get('admin_level')]+=1
H().apply_file('raw/iran-latest.osm.pbf')
print(pc.most_common()); print('fa',fa.most_common()); print('ways',ways.most_common()); print(al)
