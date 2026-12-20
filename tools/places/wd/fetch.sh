#!/bin/bash
# Wikidata: GeoNames id (P1566) → Persian label, per country (ISO alpha-2 via P297). Output wd_<CC>.tsv (gid \t fa label)
cd /workspace/work/nj/tools/places/wd
for cc in $(cut -f1 ../raw/countryInfo.txt | grep -v '^#'); do
  [ "$cc" = "IR" ] && continue; [ -s wd_$cc.tsv ] && continue
  q="SELECT ?gn ?l WHERE { ?c wdt:P297 \"$cc\". ?i wdt:P17 ?c; wdt:P1566 ?gn; rdfs:label ?l. FILTER(lang(?l)=\"fa\") }"
  curl -s -m 90 -G https://query.wikidata.org/sparql --data-urlencode "query=$q" -H "Accept: text/tab-separated-values" -H "User-Agent: Nojum/1.0 (offline data build)" -o wd_$cc.tmp && mv wd_$cc.tmp wd_$cc.tsv
  sleep 0.5
done
echo DONE > done.flag
