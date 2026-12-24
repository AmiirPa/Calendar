#!/bin/bash
# v12.0.6: JPL Horizons apparent geocentric RA/Dec (QUANTITIES=2, airless, ICRF-based apparent of date) at fixed UT instants
. "$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/../nj_env.sh"   # NJ_ROOT + NJ_TOOLS, relative defaults
O=$NJ_ROOT/docs/sources/horizons; mkdir -p $O
T="'2451545.0','2455362.5','2459205.25','2461365.5','2464388.75','2444369.5'"
for b in 10 301 199 299 499 599 699 799 899; do
  curl -s -G "https://ssd.jpl.nasa.gov/api/horizons.api" --data-urlencode "format=text" --data-urlencode "COMMAND='$b'" --data-urlencode "OBJ_DATA='NO'" \
   --data-urlencode "EPHEM_TYPE='OBSERVER'" --data-urlencode "CENTER='500@399'" --data-urlencode "TLIST=$T" --data-urlencode "TLIST_TYPE='JD'" --data-urlencode "TIME_TYPE='UT'" \
   --data-urlencode "QUANTITIES='2,20'" --data-urlencode "ANG_FORMAT='DEG'" --data-urlencode "EXTRA_PREC='YES'" > $O/h_$b.txt
  echo "$b $(sed -n '/SOE/,/EOE/p' $O/h_$b.txt | wc -l)"
done
