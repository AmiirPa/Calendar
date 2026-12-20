import json,wd
SEL='''SELECT ?i ?coord ?cc ?fa ?en ?ar ?fawiki ?adm ?admfa ?inst (GROUP_CONCAT(DISTINCT ?bur;separator=",") AS ?burial) (GROUP_CONCAT(DISTINCT ?osmw;separator=",") AS ?osm) WHERE {
 %s
 ?i wdt:P625 ?coord.
 OPTIONAL{?i wdt:P17 ?c. ?c wdt:P297 ?cc.}
 OPTIONAL{?i rdfs:label ?fa FILTER(lang(?fa)="fa")}
 OPTIONAL{?i rdfs:label ?en FILTER(lang(?en)="en")}
 OPTIONAL{?i rdfs:label ?ar FILTER(lang(?ar)="ar")}
 OPTIONAL{?fawiki schema:about ?i; schema:isPartOf <https://fa.wikipedia.org/>.}
 OPTIONAL{?i wdt:P131 ?adm. OPTIONAL{?adm rdfs:label ?admfa FILTER(lang(?admfa)="fa")}}
 OPTIONAL{?bur wdt:P119 ?i.}
 OPTIONAL{?i wdt:P402 ?osmw.}
} GROUP BY ?i ?coord ?cc ?fa ?en ?ar ?fawiki ?adm ?admfa ?inst'''
A='?i wdt:P31/wdt:P279* wd:Q136868. BIND("imamzadeh" AS ?inst)'
B='VALUES ?c0 {wd:Q794 wd:Q796 wd:Q858 wd:Q851 wd:Q889 wd:Q227 wd:Q843 wd:Q822 wd:Q79 wd:Q810 wd:Q817 wd:Q842 wd:Q846 wd:Q398 wd:Q874 wd:Q232 wd:Q863 wd:Q265} ?i wdt:P17 ?c0. VALUES ?t {wd:Q162875 wd:Q381885 wd:Q697295 wd:Q12780470 wd:Q2071948 wd:Q1631097} ?i wdt:P31 ?t. BIND(STR(?t) AS ?inst)'
out={}
for name,w in (('A',A),('B',B)):
    rows=wd.q(SEL%w); print(name,len(rows))
    for r in rows:
        r={k:v['value'] for k,v in r.items()}; q=r['i'].rsplit('/',1)[1]
        if q in out: 
            if name=='A': out[q]['inst']='imamzadeh'
            continue
        out[q]=r
json.dump(out,open('raw/wd.json','w'),ensure_ascii=False,indent=0); print(len(out))
