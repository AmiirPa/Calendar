#!/bin/bash
# Responsive gate: every route (5 main tabs, every tab of every merged Tools entry, all feature pages) at 320 / 412 / 840 dp and a
# landscape phone (892 × 412 dp), light, font 1.0 (+ 320 dp × 1.3): no node laid out past the window's edges, no text outside the
# window or cut by its clip (horizontal overflow). Touch targets < 48 dp are listed (report only). Each config runs in chunks.
# Usage: test/v13/resp_gate.sh run <cfg> [chunk]   ·   test/v13/resp_gate.sh collect
N=${NJ_ROOT:-$(cd "$(dirname "$0")/../.." && pwd)}; O=${RESP_OUT:-/tmp/respgate}; mkdir -p $O
cfg() { case $1 in 320) echo "-Dpxw=960 -Dpxh=2040 -Ddp=320";; 320f) echo "-Dpxw=960 -Dpxh=2040 -Ddp=320";; 412) echo "-Dpxw=1080 -Dpxh=2340 -Ddp=412";;
  840) echo "-Dpxw=1680 -Dpxh=2400 -Ddp=840";; land) echo "-Dpxw=2676 -Dpxh=1236 -Ddp=892";; esac; }
if [ "$1" = run ]; then c=$2; from=${3:-0}; n=${4:-300}; fs=1.0; [ $c = 320f ] && fs=1.3
  NJ_JOPTS="$(cfg $c) -Drtag=$c" timeout 3000 $N/test/v9/run.sh $O "light;kv font.scale $fs;wait 300;resp $from $n" > $O/log_${c}_$from.txt 2>&1; exit; fi
tot=0; fail=0; for f in $O/resp_*.tsv; do b=$(awk -F'\t' '$2>0' $f | wc -l); r=$(wc -l < $f); tot=$((tot+r)); [ $b -gt 0 ] && { fail=1; echo "FAIL $(basename $f): $b route(s)"; awk -F'\t' '$2>0 {print "  "$1": "$3}' $f | head -20; }; done
echo "resp gate: $tot route checks, touch<48 listed: $(cat $O/resp_*.tsv | grep -o 'TOUCH [A-Za-z]*' | sort | uniq -c | tr '\n' ' ')"
[ $fail -eq 0 ] && echo "RESP GATE PASS" || { echo "RESP GATE FAIL"; exit 1; }
