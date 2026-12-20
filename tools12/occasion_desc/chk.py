import sys; sys.path.insert(0,'.')
from mw import get
def chk(site,names):
    for i in range(0,len(names),50):
        d=get(site,dict(action='query',titles='|'.join(names[i:i+50]),redirects=1,prop='info|pageprops',ppprop='disambiguation'))
        q=d['query']; al={r['from']:r['to'] for r in q.get('normalized',[])+q.get('redirects',[])}
        ok={p['title']:(p.get('length'),'DISAMBIG' if 'pageprops' in p and 'disambiguation' in p['pageprops'] else '') for p in q['pages'] if not p.get('missing')}
        for n in names[i:i+50]:
            x=n
            while x in al: x=al[x]
            print(site,n,'->',x if x in ok else 'MISSING', *ok.get(x,('','')))
if __name__=='__main__':
    chk(sys.argv[1], sys.argv[2].split('|'))
