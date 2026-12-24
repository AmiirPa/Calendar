#!/bin/bash
# 12.0.14 packaging + gates (run after gate12 1214 PASS)
. "$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/../nj_env.sh"   # NJ_ROOT + NJ_TOOLS, relative defaults
cd $NJ_ROOT
VC=1214 VN=12.0.14 ./build.sh pkg || { echo "PKG FAILED"; exit 1; }
cp out/nojum.apk out/nojum-v12.0.14.apk
echo "== notif13"; bash test/v12/notif13.sh 2>&1 | tail -3
echo "== prayer"; bash test/cal/prayer_gate.sh 2>&1 | tail -2
echo "== widget"; python3 test/v12/widget_gate.py 2>&1 | tail -2
echo "== battery"; python3 test/v12/battery_gate.py 2>&1 | tail -2
echo "== settings_wiring"; python3 test/v12/settings_wiring.py 2>&1 | tail -3
echo "== saad"; python3 test/v12/saad_source_gate.py 2>&1 | tail -1
T=$NJ_TOOLS; BT=$(ls -d $T/android-sdk/build-tools/* 2>/dev/null | tail -1)
echo "== apksigner"; java -jar $(find $T -name apksigner.jar | head -1) verify --verbose out/nojum-v12.0.14.apk | head -4
echo "== badging"; $(find $T -name aapt2 -type f | head -1) dump badging out/nojum-v12.0.14.apk | head -1
sha256sum out/nojum-v12.0.14.apk; stat -c %s out/nojum-v12.0.14.apk

