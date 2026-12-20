import requests,sys,json
def q(s):
    r=requests.get('https://query.wikidata.org/sparql',params={'query':s,'format':'json'},headers={'User-Agent':'Nojum/1.0 (offline data build)'},timeout=110)
    r.raise_for_status(); return r.json()['results']['bindings']
if __name__=='__main__':
    for b in q(sys.stdin.read()): print({k:v['value'] for k,v in b.items()})
