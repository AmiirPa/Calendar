#!/bin/bash
# bg.sh <name> <command...> : runs detached, ALL output in /tmp/bg_<name>.log, exit code in /tmp/bg_<name>.done
n=$1; shift; rm -f /tmp/bg_$n.done
setsid nohup bash -c "{ $*; } > /tmp/bg_$n.log 2>&1; echo \$? > /tmp/bg_$n.done" > /dev/null 2>&1 &
echo "started $n"
