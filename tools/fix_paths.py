#!/usr/bin/env python3
"""Rewrite hard-coded paths of the original build machine (/workspace/work/nj = repo root,
/workspace/work/tools = toolchain) in test/ and tools/ scripts to $NJ_ROOT / $NJ_TOOLS.

usage: python3 tools/fix_paths.py [dir...]      (default: test tools)   — idempotent

  shell  : N=/workspace/work/nj        -> repo root from the script's own location (or $NJ_ROOT)
           /workspace/work/tools       -> ${NJ_TOOLS:-/workspace/work/tools}
           $N/build/jars               -> ${NJ_BUILD:-$N/build}/jars
  python : '/workspace/work/nj...'     -> NJ_ROOT + '...'
  kotlin : "/workspace/work/nj..."     -> "${System.getenv("NJ_ROOT") ?: "."}..."   (shell runners export NJ_ROOT)
"""
import os, re, sys

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..'))
OLD = '/workspace/work/nj'
TOOLS = '/workspace/work/tools'


def rel_up(path):
    depth = os.path.relpath(path, ROOT).count(os.sep)
    return '/'.join(['..'] * depth) or '.'


def fix_sh(path, s):
    up = rel_up(path)
    if OLD in s:
        root_def = 'NJ_ROOT=${NJ_ROOT:-$(cd "$(dirname "$0")/%s" && pwd)}; export NJ_ROOT   # repo root\n' % up
        s = re.sub(re.escape(OLD) + r'(?![A-Za-z0-9_.-])', '$NJ_ROOT', s)
        lines = s.split('\n')
        i = 0
        while i < len(lines) and (lines[i].startswith('#') or lines[i].startswith('set ')):
            i += 1
        lines.insert(i, root_def.rstrip('\n'))
        s = '\n'.join(lines)
    s = re.sub(r'(?<!:-)' + re.escape(TOOLS) + r'(?![A-Za-z0-9_.-])', '${NJ_TOOLS:-%s}' % TOOLS, s)
    s = re.sub(r'(?<!:-)\$(N|R|NJ|NJ_ROOT)/build/', r'${NJ_BUILD:-$\1/build}/', s)
    return s


def fix_py(path, s):
    if OLD not in s:
        return s
    up = rel_up(path)
    s = re.sub(r"([fbrFBR]?)(['\"])" + re.escape(OLD) + r"(?![A-Za-z0-9_.-])", r"NJ_ROOT + \1\2", s)
    if OLD in s:   # inside a longer string (docstring/comment): plain text replacement
        s = s.replace(OLD, '$NJ_ROOT')
    hdr = ("import os as _os\nNJ_ROOT = _os.environ.get('NJ_ROOT') or _os.path.abspath(_os.path.join(_os.path.dirname(_os.path.abspath(__file__)), '%s'))\n" % up)
    lines = s.split('\n')
    i = 0
    while i < len(lines) and (lines[i].startswith('#!') or re.match(r'#.*coding[:=]', lines[i])):
        i += 1
    lines.insert(i, hdr.rstrip('\n'))
    return '\n'.join(lines)


def fix_kt(path, s):
    return re.sub(r'"' + re.escape(OLD) + r'(?![A-Za-z0-9_.-])', '"${System.getenv("NJ_ROOT") ?: "."}', s)


def main(dirs):
    changed = []
    for d in dirs:
        for dp, _, fs in os.walk(os.path.join(ROOT, d)):
            for f in fs:
                p = os.path.join(dp, f)
                if p == os.path.abspath(__file__):
                    continue
                fn = {'.sh': fix_sh, '.py': fix_py, '.kt': fix_kt}.get(os.path.splitext(f)[1])
                if not fn:
                    continue
                try:
                    s = open(p, encoding='utf-8').read()
                except UnicodeDecodeError:
                    continue
                n = fn(p, s)
                if n != s:
                    open(p, 'w', encoding='utf-8').write(n)
                    changed.append(os.path.relpath(p, ROOT))
    print('\n'.join(changed))
    print(len(changed), 'files changed')


if __name__ == '__main__':
    main(sys.argv[1:] or ['test', 'tools'])
