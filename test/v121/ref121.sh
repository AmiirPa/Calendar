#!/bin/bash
. "$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/../../nj_env.sh"   # NJ_ROOT + NJ_TOOLS, relative defaults
. $NJ_ROOT/tools121/env.sh; N=$NJ_ROOT; O=/tmp/ref121; mkdir -p $O
CP=$J/core.jar:$J/astro.jar:$J/cal.jar:$N/build/ref/astronomy.jar
rm -rf $O; $KC -jvm-target 17 -nowarn -cp $CP -d $O $N/test/v121/Ref121.kt 2>&1 | grep -E "error" -A2 | head -30; [ -d $O/com ] || exit 1
java -Xss8m -cp $O:$CP:$STD ir.nojum.calendar.test.v121.Ref121Kt
