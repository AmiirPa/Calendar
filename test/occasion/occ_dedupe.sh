#!/bin/bash
# v13.1.4 duplicate-occasion gate: compiles test/occasion/OccNormKeys.kt against the built cal/core jars and runs occ_dedupe_gate.py
# (data check + Kotlin/Python key agreement). Exit 0 = PASS.
. "$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/../../nj_env.sh"   # NJ_ROOT + NJ_TOOLS, relative defaults
set -e -o pipefail
T=$NJ_TOOLS; export JAVA_HOME=$T/jdk-17.0.21+9 PATH=$T/jdk-17.0.21+9/bin:$PATH
N=$(cd "$(dirname "$0")/../.." && pwd); J=${NJ_BUILD:-$N/build}/jars; STD=$T/kotlinc/kotlinc/lib/kotlin-stdlib.jar; O=$(mktemp -d)
$T/kotlinc/kotlinc/bin/kotlinc -jvm-target 17 -nowarn -cp $J/core.jar:$J/cal.jar -d $O $N/test/occasion/OccNormKeys.kt
python3 $N/test/occasion/occ_dedupe_gate.py --kotlin $O:$J/core.jar:$J/cal.jar:$STD
