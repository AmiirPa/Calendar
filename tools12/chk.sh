#!/bin/bash
# chk.sh <outdir> "<script>" : JVM render + overlap check; prints issue summary
N=/workspace/work/nj; O=$1; rm -rf $O; mkdir -p $O
CHECK=t timeout 900 $N/test/v9/run.sh $O "$2" > $O/log.txt 2>&1
tail -2 $O/log.txt; cut -c1-140 $O/check/t.txt | grep -v "^== .*: 0 issue" | head -60
