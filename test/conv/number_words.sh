#!/bin/bash
# review 5-H3: NumberWords round-trip test (needs build/jars/core.jar + conv.jar).
. "$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/../../nj_env.sh"   # NJ_ROOT + NJ_TOOLS, relative defaults
N=${NJ_ROOT:-$(cd "$(dirname "$0")/../.." && pwd)}; T=$NJ_TOOLS; export JAVA_HOME=$T/jdk-17.0.21+9 PATH=$T/jdk-17.0.21+9/bin:$PATH
J=${NJ_BUILD:-$N/build}/jars; STD=$T/kotlinc/kotlinc/lib/kotlin-stdlib.jar; O=/tmp/nj_words; rm -rf $O; mkdir -p $O
CP=$J/core.jar:$J/conv.jar
$T/kotlinc/kotlinc/bin/kotlinc -jvm-target 17 -nowarn -cp $CP -d $O $N/test/conv/NumberWordsTest.kt 2>&1 | grep -E "error" -A2
java -cp $O:$CP:$STD convtest.words.NumberWordsTestKt
