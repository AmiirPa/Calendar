#!/bin/bash
# v12: runs test/v10/gate.sh on a SNAPSHOT of build/jars (so rebuilding while the gate runs cannot corrupt it).
# On PASS, test/v10/gate.ok is written by gate.sh; we also record which jar hashes passed in test/v12/gate_pass_<tag>.txt
. "$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/../../nj_env.sh"   # NJ_ROOT + NJ_TOOLS, relative defaults
N=$NJ_ROOT; tag=${1:-snap}; S=/tmp/gatejars_$tag; rm -rf $S; mkdir -p $S; cp $N/build/jars/*.jar $S/
(cd $S && md5sum *.jar) > $N/test/v12/gate_jars_$tag.txt
rm -f /tmp/v9prev/c/ok; mkdir -p /tmp/gsmoke; NJ_JARS=$S $N/test/v9/run.sh /tmp/gsmoke "w 360;wait 100;shot s" > /dev/null 2>&1
NJ_JARS=$S bash $N/test/v10/gate.sh; rc=$?
[ $rc -eq 0 ] && cp $N/test/v12/gate_jars_$tag.txt $N/test/v12/gate_pass_$tag.txt
exit $rc
