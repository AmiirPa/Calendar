#!/bin/bash
# Privacy gate: nothing personal or machine-specific in the tracked files.
#  1. no absolute machine paths (the sandbox work-space root, home directories) in code or text;
#  2. no e-mail address except a GitHub noreply one (users.noreply.github.com) — plus the public institutional contacts that are
#     part of vendored third-party data kept verbatim (JPL Horizons output headers, the NOAA WMM licence README), listed in ALLOW
#     (the README's public NOAA contact number is listed there too);
#  3. no phone number (Iranian mobile / landline, international +CC forms, NANP, tel: links) in code or text;
#  4. no image metadata in any tracked PNG / WebP / JPEG (text chunks, EXIF / XMP / IPTC, timestamps) — test/image_meta.py.
# Usage: test/privacy_gate.sh   (exit 1 on any hit)
N=$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd); cd "$N" || exit 1
python3 - <<'PY' || exit 1
import re, subprocess, sys
files = subprocess.run(['git', 'ls-files', '-z'], capture_output=True).stdout.decode().split('\0')
ROOTS = '/work' + 'space(?:/|\\b)|/ho' + 'me/[A-Za-z0-9_.-]+'   # split so this line does not match itself
PATH = re.compile(r'(?:^|[\s"\'=:(`,])(' + ROOTS + ')')
MAIL = re.compile(r'[A-Za-z0-9._%+-]+@[A-Za-z0-9-]+(?:\.[A-Za-z0-9-]+)*\.[A-Za-z]{2,}')
ALLOW = {'Jon.D.Giorgini@jpl.nasa.gov': 'JPL Horizons output header (docs/sources, verbatim)',
         'geomag.models@noaa.gov': 'NOAA WMM licence README (verbatim)',
         '(303) 497-4642': 'NOAA NCEI public contact line in the WMM licence README (verbatim)'}
PHONE = re.compile(r'\+98[ -]?9\d{2}[ -]?\d{3}[ -]?\d{4}|(?<![\d.])09\d{9}(?!\d)|(?<!\d)0[1-8]\d-\d{8}(?!\d)|[۰][۹][۰-۹]{9}'
                   r'|\+[1-9]\d{0,2}[ -]\d{2,4}[ -]\d{3,4}[ -]?\d{3,4}|\(\d{3}\) ?\d{3}-\d{4}|(?<![\d-])\d{3}-\d{3}-\d{4}(?![\d-])|tel:[+\d]')
bad = []
for f in files:
    if not f: continue
    try: b = open(f, 'rb').read()
    except OSError: continue
    if b'\0' in b[:8192]: continue                      # binary (images are checked below)
    s = b.decode('utf-8', 'replace')
    for i, l in enumerate(s.split('\n'), 1):
        for m in PATH.finditer(l): bad.append(f'{f}:{i}: machine path {m.group(1)}')
        for m in MAIL.finditer(l):
            e = m.group(0)
            if not e.endswith('@users.noreply.github.com') and e not in ALLOW: bad.append(f'{f}:{i}: e-mail {e}')
        for m in PHONE.finditer(l):
            if m.group(0) not in ALLOW: bad.append(f'{f}:{i}: phone-like number {m.group(0)}')
print('privacy text: ' + ('clean' if not bad else f'FAIL ({len(bad)})'))
for x in bad[:200]: print('  ' + x)
sys.exit(1 if bad else 0)
PY
python3 "$N/test/image_meta.py" || { echo "privacy gate: FAIL (image metadata)"; exit 1; }
echo "privacy gate: PASS"
