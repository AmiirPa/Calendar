#!/bin/bash
# Refresh out/src/nojum-latest-source-code.zip (+ assets zip when assets changed). Usage: tools121/snap.sh [assets]
. "$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/../nj_env.sh"   # NJ_ROOT + NJ_TOOLS, relative defaults
N=$NJ_ROOT; cd $N; mkdir -p out/src
rm -f out/src/nojum-latest-source-code.zip
zip -qr out/src/nojum-latest-source-code.zip src res android api keys docs build.sh kc.sh bg.sh tools121 *.md test -x '*.class' '*/__pycache__/*' 'test/*.png' 'test/*.jpg' '*.jar' '*.log' 'test/app/*' 'test/feat/*.png'
if [ "$1" = assets ] || [ ! -f out/src/nojum-latest-source-assets.zip ] || [ -n "$(find assets -newer out/src/nojum-latest-source-assets.zip -type f | head -1)" ]; then
  rm -f out/src/nojum-latest-source-assets.zip; zip -q0r out/src/nojum-latest-source-assets.zip assets; fi
ls -la out/src/nojum-latest-*
