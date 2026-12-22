#!/bin/bash
# v13.1.2 sky freeze gate: (1) 3D per-frame CPU (ephemeris path) p95 ≤ 8 ms at every time-lapse rate (JVM),
# (2) sky tab: 10 s idle redraws ≤ 30 fps and no frame > 16 ms of draw work, (3) static: textures decoded off the GL thread,
# star meshes prepared off the GL thread, the async-bitmap LRU bounded by bytes, shimmer = ambient motion.
N=$(cd "$(dirname "$0")/../.." && pwd); set -o pipefail; fail=0
$N/test/v13/sky_perf.sh | tee /tmp/sky_perf.txt | grep -E "SkyData|PERF" || fail=1
out=$(JAVA_TOOL_OPTIONS="-Dtab=2 -Ddur=10" $N/test/perf/run.sh skytab 2>&1 | grep -E "idle|max frame")
echo "$out"
fr=$(echo "$out" | sed -n 's/.*idle: frames=\([0-9]*\).*/\1/p'); mx=$(echo "$out" | sed -n 's/.*max frame \([0-9.]*\) ms.*/\1/p')
[ -n "$fr" ] && [ "$fr" -le 300 ] || { echo "FAIL sky tab redraws $fr in 10 s (> 30 fps)"; fail=1; }
python3 - "$mx" <<'PY' || fail=1
import sys; v=float(sys.argv[1] or 99); print(("ok" if v<=16 else "FAIL")+f" sky tab max frame {v} ms (≤16)"); sys.exit(0 if v<=16 else 1)
PY
python3 - "$N" <<'PY' || fail=1
import sys,re; N=sys.argv[1]; S=N+'/src/main/java/ir/nojum/calendar/'
gl=open(S+'gfx/gl/GlCore.kt').read(); sc=open(S+'gfx/gl/Scenes.kt').read(); ag=open(S+'app/AndroidG2.kt').read(); c13=open(S+'gfx/ui/Comp13.kt').read(); sk=open(S+'gfx/ui/Sky13.kt').read()
chk=[('textures decoded on a worker', 'pool.execute { try { decode(' in gl),
     ('uploads per frame capped', 'uploadsThisFrame < uploadsPerFrame' in gl),
     ('star meshes prepared off GL thread', '"nj-sky3d"' in sc and 'ArrayList<Float>()\n        for (i in 0 until st.size' not in sc),
     ('async LRU bounded by bytes', 'ASYNC_BUDGET' in ag and 'size > 14 }' not in ag),
     ('shimmer is ambient', 'Ui.ambient()' in c13[c13.index('fun shimmer'):c13.index('fun badge')]),
     ('no Lunar.info in phase strip draw', 'Lunar.info' not in sk[sk.index('fun phaseStrip'):sk.index('fun planets')])]
bad=[n for n,ok in chk if not ok]
for n,ok in chk: print(('ok   ' if ok else 'FAIL ')+n)
sys.exit(1 if bad else 0)
PY
[ $fail = 0 ] && echo "SKY GATE OK" || { echo "SKY GATE FAILED"; exit 1; }
