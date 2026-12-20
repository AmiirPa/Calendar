#!/bin/bash
T=/workspace/work/tools; export JAVA_HOME=$T/jdk-17.0.21+9 PATH=$T/jdk-17.0.21+9/bin:$PATH
cd /workspace/work/nj/tools/astro
for y in $(seq 1921 20 2121); do e=$((y+20)); [ $e -gt 2123 ] && e=2123
  [ -s out/sc_$y.tsv ] || nice -n 10 java -Xmx512m -cp /tmp/astro_new:/workspace/work/nj/build/jars/core.jar:$T/kotlinc/kotlinc/lib/kotlin-stdlib.jar GenScorpioKt $y $e out/sc_$y.tsv &
done; wait; echo DONE > out/done
