#!/bin/bash
# v13.1.2: no dialog/sheet/permission request on cold start. (1) LaunchPolicy on JVM for fresh/upgrade(1220,1311) states;
# (2) static: MainActivity.onCreate calls no AlertDialog / offer* / askConfirmPlace / requestPermissions.
. "$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/../../nj_env.sh"   # NJ_ROOT + NJ_TOOLS, relative defaults
T=$NJ_TOOLS; export JAVA_HOME=$T/jdk-17.0.21+9 PATH=$T/jdk-17.0.21+9/bin:$PATH
N=${NJ_ROOT:-$(cd "$(dirname "$0")/../.." && pwd)}; J=${NJ_BUILD:-$N/build}/jars; STD=$T/kotlinc/kotlinc/lib/kotlin-stdlib.jar; O=/tmp/launchgate; rm -rf $O; mkdir -p $O
CP=$J/core.jar:$J/astro.jar:$J/cal.jar:$J/places.jar:$J/ikh.jar:$J/conv.jar:$J/data.jar:$J/gl.jar:$J/ui.jar
$T/kotlinc/kotlinc/bin/kotlinc -jvm-target 17 -nowarn -cp $CP -d $O $N/test/v13/LaunchTest.kt 2>&1 | grep -E "error" -A2
java -cp $O:$CP:$STD ir.nojum.calendar.test.v13.LaunchTest || exit 1
python3 - "$N/src/main/java/ir/nojum/calendar/app/MainActivity.kt" <<'PY' || exit 1
import re,sys
s=open(sys.argv[1]).read()
i=s.index('override fun onCreate('); d=0; j=s.index('{',i)
for k in range(j,len(s)):
    if s[k]=='{': d+=1
    elif s[k]=='}':
        d-=1
        if d==0: body=s[j:k]; break
bad=[w for w in ['AlertDialog','offerMigration','offerSimple','askConfirmPlace','askFirstRunPermissions','requestPermissions','showDialog'] if w in body]
gone=[w for w in ['fun offerMigration','fun offerSimple','fun askFirstRunPermissions','fun askConfirmPlace'] if w in s]
print('static onCreate:', 'clean' if not bad and not gone else f'FAIL {bad} {gone}'); sys.exit(1 if bad or gone else 0)
PY
echo "launch gate: PASS"
