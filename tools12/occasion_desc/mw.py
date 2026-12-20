"""Tiny cached MediaWiki API client (fa.wikipedia / fa.wikishia)."""
import json, os, time, hashlib, urllib.request, urllib.parse, threading
HERE = os.path.dirname(os.path.abspath(__file__))
CACHE = os.path.join(HERE, 'cache'); os.makedirs(CACHE, exist_ok=True)
UA = {'User-Agent': 'Nojum/1.0 (offline data build)'}
API = {'wp': 'https://fa.wikipedia.org/w/api.php', 'ws': 'https://fa.wikishia.net/w/api.php', 'wd': 'https://www.wikidata.org/w/api.php'}
_lock = {'wp': threading.Semaphore(2), 'ws': threading.Semaphore(3), 'wd': threading.Semaphore(2)}

def get(site, params, use_cache=True):
    params = dict(params, format='json', formatversion=2)
    url = API[site] + '?' + urllib.parse.urlencode(sorted(params.items()))
    h = os.path.join(CACHE, site + '_' + hashlib.sha1(url.encode()).hexdigest() + '.json')
    if use_cache and os.path.exists(h):
        return json.load(open(h, encoding='utf-8'))
    err = None
    for i in range(4):
        try:
            with _lock[site]:
                r = urllib.request.urlopen(urllib.request.Request(url, headers=UA), timeout=60).read()
                time.sleep(0.25 if site == 'wp' else 0.2)
            d = json.loads(r)
            if 'error' in d and d['error'].get('code') in ('ratelimited', 'maxlag'):
                raise RuntimeError(d['error'])
            json.dump(d, open(h, 'w', encoding='utf-8'), ensure_ascii=False)
            return d
        except Exception as e:
            err = e; time.sleep(10 * (i + 1))
    raise RuntimeError('api failed %s %s' % (url, err))
