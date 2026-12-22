#!/bin/bash
# v13.1.2 motion gate: (1) JVM — Motion.on/live/countUp under master/level/area/reduce-motion/saver/idle (MotionTest.kt);
# (2) home harness with motion on — no ambient frame after 20 s idle, no two ambient frames closer than 32 ms (≤ 30 fps);
# (3) static — every home live layer goes through Motion.tick, host stop rule keeps the 20 s limit, settings card lists every area.
T=${NJ_TOOLS:-/workspace/work/tools}; export JAVA_HOME=$T/jdk-17.0.21+9 PATH=$T/jdk-17.0.21+9/bin:$PATH
N=$(cd "$(dirname "$0")/../.." && pwd); J=${NJ_BUILD:-$N/build}/jars; STD=$T/kotlinc/kotlinc/lib/kotlin-stdlib.jar; O=/tmp/motiongate; rm -rf $O; mkdir -p $O; fail=0
CP=$J/core.jar:$J/astro.jar:$J/cal.jar:$J/places.jar:$J/ikh.jar:$J/conv.jar:$J/data.jar:$J/gl.jar:$J/ui.jar
$T/kotlinc/kotlinc/bin/kotlinc -jvm-target 17 -nowarn -cp $CP -d $O $N/test/v13/MotionTest.kt 2>&1 | grep -E "error" -A2
java -cp $O:$CP:$STD ir.nojum.calendar.test.v13.MotionTestKt || fail=1
out=$($N/test/perf/run.sh motion ui.lite=false 2>&1 | grep -E "motion:|idle:")
echo "$out"
late=$(echo "$out" | sed -n 's/.*after 20 s idle=\([0-9]*\).*/\1/p'); gap=$(echo "$out" | sed -n 's/.*ambient gap=\([0-9]*\) ms.*/\1/p')
[ "$late" = 0 ] && echo "ok   no ambient frame after 20 s idle" || { echo "FAIL ambient frames after 20 s idle: $late"; fail=1; }
[ -z "$gap" ] || [ "$gap" -ge 32 ] && echo "ok   ambient ≤ 30 fps (shortest gap ${gap:-none} ms)" || { echo "FAIL ambient gap $gap ms"; fail=1; }
python3 - "$N" <<'PY' || fail=1
import sys,re; S=sys.argv[1]+'/src/main/java/ir/nojum/calendar/'
h=open(S+'gfx/ui/Home13.kt').read(); m=open(S+'gfx/ui/Motion.kt').read(); hv=open(S+'app/UiHostView.kt').read(); sc=open(S+'gfx/ui/Screens.kt').read()
lives=re.findall(r'\.live = \{(.*?)\n', h)
chk=[('home live layers use Motion.tick / countUp', len(lives)>=5 and all(('Motion.tick' in l) or ('countUp' in h) for l in lives)),
     ('no vsync request in live layers', all('Ui.frame()' not in l for l in lives)),
     ('Motion.live has the 20 s idle stop', 'IDLE_MS = 20_000L' in m and 'Ui.now - Ui.lastTouch < IDLE_MS' in m),
     ('reduce-motion and battery saver turn motion off', 'Ui.reduceMotion || Ui.saver' in m),
     ('host keeps the 20 s limit for motion loops', 'Ui.needMotion && idleMs < 20_000L' in hv),
     ('host ambient capped at 30 fps', 'coerceIn(5, 30)' in hv),
     # v13.1.5: the occasion hero on an occasion day loops continuously (user request) — at <= 30 fps, off in battery saver /
     # reduce motion / when the «صحنه‌ی مناسبت‌ها» area is off, only while drawn, and stopped 5 min after the last touch
     ('occasion hero loop: 33 ms, saver/reduce-motion/idle stop', 'Ui.needScene && !powerSave && !Ui.saver && !Ui.reduceMotion && now - Ui.lastTouch < Ui.sceneIdleMs) { postInvalidateDelayed(33L)' in hv and 'sceneIdleMs = 300_000L' in open(S+'gfx/ui/Node.kt').read()),
     ('occasion hero asks only when the area is on', 'O.animating && Motion.on("occasion")' in h),
     ('settings card: master, level, every area', 'sw("پویانمایی"' in sc and 'listOf("خاموش", "ملایم", "کامل")' in sc and 'Motion.AREAS.map' in sc)]
for n,ok in chk: print(('ok   ' if ok else 'FAIL ')+n)
sys.exit(0 if all(ok for _,ok in chk) else 1)
PY
[ $fail = 0 ] && echo "MOTION GATE OK" || { echo "MOTION GATE FAILED"; exit 1; }
