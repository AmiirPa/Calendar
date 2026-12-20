#!/bin/bash
# Wikidata Iran items with coordinates: QID, fa label, fawiki title, coord, GeoNames id, en label. Sliced by longitude.
cd "$(dirname "$0")"
for lo in $(seq 43 63); do
  f=wd_ir_$lo.tsv; [ -s $f ] && continue
  q="SELECT ?i ?fa ?fw ?lat ?lon ?gn ?en WHERE { ?i wdt:P17 wd:Q794; p:P625/psv:P625 [wikibase:geoLatitude ?lat; wikibase:geoLongitude ?lon]. FILTER(?lon>=$lo && ?lon<$((lo+1)))
   OPTIONAL{?i rdfs:label ?fa FILTER(lang(?fa)='fa')} OPTIONAL{?fwa schema:about ?i; schema:isPartOf <https://fa.wikipedia.org/>; schema:name ?fw}
   OPTIONAL{?i wdt:P1566 ?gn} OPTIONAL{?i rdfs:label ?en FILTER(lang(?en)='en')} }"
  curl -s -m 110 -G https://query.wikidata.org/sparql --data-urlencode "query=$q" -H "Accept: text/tab-separated-values" -H "User-Agent: Nojum/1.0 (offline data build)" -o $f.tmp && grep -q '^?i' $f.tmp && mv $f.tmp $f
  echo $lo $(wc -l < $f 2>/dev/null)
done
