#!/bin/bash
# v13.1.2 occasion-scene coverage: test/occasion/coverage.sh [jalali year]  (needs the built jars, NJ_BUILD)
T=${NJ_TOOLS:-/workspace/work/tools}; export JAVA_HOME=$T/jdk-17.0.21+9 PATH=$T/jdk-17.0.21+9/bin:$PATH
N=$(cd "$(dirname "$0")/../.." && pwd); J=${NJ_BUILD:-$N/build}/jars; O=/tmp/occcoverage; mkdir -p $O
CP=$(ls $J/*.jar | grep -v "app.jar\|r.jar" | tr '\n' ':')
$T/kotlinc/kotlinc/bin/kotlinc -nowarn -cp $CP -d $O $N/test/occasion/OccCoverage.kt 2>&1 | grep -B1 -A2 error
cd $N && java -cp $O:$CP:$T/kotlinc/kotlinc/lib/kotlin-stdlib.jar OccCoverageKt "$@"
