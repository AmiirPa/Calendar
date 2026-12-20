#!/bin/bash
# Compile places module + PlaceRelPos (api/) + test on the JVM against tools12/fa_names/out/* (does not touch build/ or src/).
set -e
export JAVA_HOME=/workspace/work/tools/jdk-17.0.21+9; export PATH=$JAVA_HOME/bin:$PATH
NJ=/workspace/work/nj; H=$NJ/tools12/fa_names; OUT=/tmp/fa_names_kt; A=/tmp/fa_names_assets
mkdir -p $OUT $A/places
cp $H/out/ir.bin $H/out/world.bin $H/out/ir_admgeo.tsv $A/places/
/workspace/work/tools/kotlinc/kotlinc/bin/kotlinc -nowarn -d $OUT $NJ/src/main/java/ir/nojum/calendar/core/Res.kt \
  $NJ/src/main/java/ir/nojum/calendar/places/*.kt $H/api/PlaceRelPos.kt $NJ/test/places/FaNamesRelPosTest.kt 2>&1 | grep -v '^warning' || true
java -Xmx768m -Dnj.assets=$A -cp $OUT:/workspace/work/tools/kotlinc/kotlinc/lib/kotlin-stdlib.jar fanamestest.FaNamesRelPosTestKt
