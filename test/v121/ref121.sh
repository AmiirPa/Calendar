#!/bin/bash
NJ_ROOT=${NJ_ROOT:-$(cd "$(dirname "$0")/../.." && pwd)}; export NJ_ROOT   # repo root
. $NJ_ROOT/tools121/env.sh; N=$NJ_ROOT; O=/tmp/ref121; mkdir -p $O
CP=$J/core.jar:$J/astro.jar:$J/cal.jar:${NJ_BUILD:-$N/build}/ref/astronomy.jar
rm -rf $O; $KC -jvm-target 17 -nowarn -cp $CP -d $O $N/test/v121/Ref121.kt 2>&1 | grep -E "error" -A2 | head -30; [ -d $O/com ] || exit 1
java -Xss8m -cp $O:$CP:$STD ir.nojum.calendar.test.v121.Ref121Kt
