#!/bin/bash
# Size measurement helper: the same base.apk + classes.dex → Zopfli repack → zipalign as build.sh `pkg` (= `./build.sh zop`),
# WITHOUT the release gates and WITHOUT signing (no key needed). Output: $NJ_BUILD/aligned.apk. Signing adds only META-INF (~0.1 MB).
N=${NJ_ROOT:-$(cd "$(dirname "$0")/../.." && pwd)}
exec $N/build.sh zop
