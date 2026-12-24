#!/bin/bash
# Versioned source zips for 12.1.0 (overwrite): code + v121 data.
. "$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/../nj_env.sh"   # NJ_ROOT + NJ_TOOLS, relative defaults
N=$NJ_ROOT; cd $N; mkdir -p out/src; V=${V:-12.1.0}
rm -f out/src/nojum-v$V-source-code.zip out/src/nojum-v$V-source-v121-data.zip
zip -qr out/src/nojum-v$V-source-code.zip src res android api keys docs test tools121 build.sh kc.sh bg.sh *.md -x '*.class' '*/__pycache__/*' 'test/*.png' 'test/*.jpg' '*.jar' '*.log' 'test/app/*' 'test/feat/*.png'
zip -qr out/src/nojum-v$V-source-v121-data.zip assets/v121
ls -la out/src/nojum-v$V-*
