. "$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/../nj_env.sh"   # NJ_ROOT + NJ_TOOLS, relative defaults
T=$NJ_TOOLS; export JAVA_HOME=$T/jdk-17.0.21+9 PATH=$T/jdk-17.0.21+9/bin:$PATH; export JAVA_OPTS="-Xmx3g -Xss4m"
KC=$T/kotlinc/kotlinc/bin/kotlinc; STD=$T/kotlinc/kotlinc/lib/kotlin-stdlib.jar; J=$NJ_ROOT/build/jars
