#!/bin/bash
# «سبک منوی پایین»: NavStyleTest (eight real looks, RTL slot order, ≥ 48 dp slots, 320 dp × font 1.3, 5 and 3 tabs, light/dark;
# glass looks 4–7: slide ≤ 250 ms / instant with motion off, touches outside the bar reach the page, hump / circle centred, labels never cut).
T=/workspace/work/tools; export JAVA_HOME=$T/jdk-17.0.21+9 PATH=$T/jdk-17.0.21+9/bin:$PATH
N=${NJ_ROOT:-$(cd "$(dirname "$0")/../.." && pwd)}; J=${NJ_BUILD:-$N/build}/jars; STD=$T/kotlinc/kotlinc/lib/kotlin-stdlib.jar; O=/tmp/navgate; rm -rf $O; mkdir -p $O
CP=$J/core.jar:$J/astro.jar:$J/cal.jar:$J/places.jar:$J/ikh.jar:$J/conv.jar:$J/data.jar:$J/gl.jar:$J/ui.jar
$T/kotlinc/kotlinc/bin/kotlinc -jvm-target 17 -nowarn -cp $CP -d $O $N/test/F/AwtG2.kt $N/test/v13/NavStyleTest.kt 2>&1 | grep -E "error" -A2
NJ_ROOT=$N java -Djava.awt.headless=true -cp $O:$CP:$STD ir.nojum.calendar.test.v13.NavStyleTest
