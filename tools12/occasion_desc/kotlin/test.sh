#!/bin/bash
# JVM test of the reader against assets_v12/texts/occasions_desc.sqlite (does not touch build/; only reads build/jars/places.jar for Sql12)
. "$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/../../../nj_env.sh"   # NJ_ROOT + NJ_TOOLS, relative defaults
T=$NJ_TOOLS; export JAVA_HOME=$T/jdk-17.0.21+9 PATH=$T/jdk-17.0.21+9/bin:$PATH
N=$NJ_ROOT; J=$N/build/jars; STD=$T/kotlinc/kotlinc/lib/kotlin-stdlib.jar; O=/tmp/occdesc; rm -rf $O; mkdir -p $O; D=$(dirname $0)
$T/kotlinc/kotlinc/bin/kotlinc -jvm-target 17 -nowarn -cp $J/core.jar:$J/places.jar -d $O $N/test/v12/SqlJvm.kt $D/OccasionDesc.kt $D/OccasionDescTest.kt 2>&1 | grep -E "error" -A2
java -cp $O:$J/core.jar:$J/places.jar:$STD:$T/sqlite-jdbc.jar ir.nojum.calendar.test.occdesc.OccasionDescTest
