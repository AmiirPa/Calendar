#!/bin/bash
# #100 gate: opens every Tools tile on the JVM and records the synchronous open time, first-frame time and any disk IO (assets/SQL)
# done on the UI thread (core.IoWatch). FAIL: any SQL query on the UI thread during open, or a synchronous open (build) > 1000 ms.
# JVM/AWT numbers are NOT phone numbers (software rendering, cold JIT): they rank pages, they don't prove the phone's frame time.
. "$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/../../nj_env.sh"   # NJ_ROOT + NJ_TOOLS, relative defaults
N=$NJ_ROOT; O=${1:-/tmp/openperf}; rm -rf /tmp/v9pp_g
# #105 static half (per-frame allocs, Typeface on open paths, prefs commit(), background paused under tool pages, recorder wired)
python3 $N/test/v12/perf_static.py || { echo 'OPENPERF GATE FAIL (perf_static)'; exit 1; }
NJ_PREV=/tmp/v9pp_g timeout 2400 $N/test/v9/run.sh $O 'w 412;clean;dark;wait 200;nav 0;openperf' > $O.log 2>&1
grep "^OP" $O.log > $O.tsv
python3 - "$O.tsv" <<'PY'
import sys
rows=[l.rstrip('\n').split('\t') for l in open(sys.argv[1])]
fail=[r for r in rows if 'sql:' in (r[4] if len(r)>4 else '') or int(r[2])>1000]
io=[r for r in rows if len(r)>4 and r[4]]
print('OPENPERF GATE tiles', len(rows), 'io_on_main', len(io), 'FAIL' if fail else 'PASS', [r[1] for r in fail])
sys.exit(1 if fail else 0)
PY
