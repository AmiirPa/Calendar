#!/bin/bash
# v13.1.2 supplementary-occasions gate (assets/cal/occ_added.tsv through cal/Events.kt). Exit 0 = PASS.
. "$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/../../nj_env.sh"   # NJ_ROOT + NJ_TOOLS, relative defaults
T=$NJ_TOOLS; export JAVA_HOME=$T/jdk-17.0.21+9 PATH=$T/jdk-17.0.21+9/bin:$PATH
R=${NJ_ROOT:-$(cd "$(dirname "$0")/../.." && pwd)}; O=/tmp/nj_occadded; rm -rf $O; mkdir -p $O
python3 $R/tools/occ/build_added.py > /dev/null && git -C $R diff --quiet -- assets/cal/occ_added.tsv || { echo "occ_added.tsv not reproducible from tools/occ/build_added.py"; exit 1; }
$T/kotlinc/kotlinc/bin/kotlinc -nowarn -jvm-target 17 $R/src/main/java/ir/nojum/calendar/core/Res.kt $R/src/main/java/ir/nojum/calendar/cal/*.kt $R/test/cal/OccAdded.kt -d $O 2>&1 | grep -v "^warning" | grep -B1 -A3 error
cd $R && java -cp $O:$T/kotlinc/kotlinc/lib/kotlin-stdlib.jar OccAddedKt
