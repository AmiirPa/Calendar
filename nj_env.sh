# Sourced by the build and test scripts: the repo root and the toolchain, with relative defaults (no machine-specific path).
#   NJ_ROOT  = this checkout (override to build another tree)
#   NJ_TOOLS = toolchain dir holding jdk-17.0.21+9, kotlinc/, platform/android-36, bt36/, sdk-tools/ — default: the first of
#              ./toolchain, ../tools, ../../tools (relative to this checkout) that has the JDK; set NJ_TOOLS to use another one.
_nj_here=$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)
export NJ_ROOT=${NJ_ROOT:-$_nj_here}
if [ -z "$NJ_TOOLS" ]; then
  for _d in "$_nj_here/toolchain" "$_nj_here/../tools" "$_nj_here/../../tools"; do
    if [ -d "$_d/jdk-17.0.21+9" ]; then NJ_TOOLS=$(cd "$_d" && pwd); break; fi
  done
fi
export NJ_TOOLS=${NJ_TOOLS:-$_nj_here/toolchain}
unset _nj_here _d
