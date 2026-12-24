#!/usr/bin/env python3
"""Image metadata: find (default) or strip (--strip) metadata in the tracked PNG / WebP / JPEG files, byte-level.

Metadata = PNG tEXt/zTXt/iTXt/tIME/eXIf chunks; WebP EXIF/XMP chunks; JPEG APP1 (EXIF/XMP), APP13 (IPTC) and COM segments.
Pixel data (PNG IDAT, WebP VP8/VP8L/ALPH, JPEG scans) and colour information (gAMA/sRGB/iCCP/cHRM, ICCP, APP2 ICC, JFIF, Adobe)
are copied untouched; with --strip every changed file is decoded before and after and must give identical pixels.
Usage: test/image_meta.py [--strip] [files…]   (default: every tracked image). Exit 1 if metadata is found (check mode)."""
import os, struct, subprocess, sys

R = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
PNG_META = {b'tEXt', b'zTXt', b'iTXt', b'tIME', b'eXIf'}
WEBP_META = {b'EXIF', b'XMP '}


def png(b):
    if b[:8] != b'\x89PNG\r\n\x1a\n': return b, []
    out, i, found = [b[:8]], 8, []
    while i < len(b):
        n = struct.unpack('>I', b[i:i + 4])[0]; t = b[i + 4:i + 8]; end = i + 12 + n
        if t in PNG_META: found.append(t.decode())
        else: out.append(b[i:end])
        i = end
        if t == b'IEND': break
    return b''.join(out), found


def webp(b):
    if b[:4] != b'RIFF' or b[8:12] != b'WEBP': return b, []
    i, ch, found = 12, [], []
    while i + 8 <= len(b):
        t = b[i:i + 4]; n = struct.unpack('<I', b[i + 4:i + 8])[0]; end = i + 8 + n + (n & 1)
        if t in WEBP_META: found.append(t.decode().strip())
        else: ch.append(bytearray(b[i:end]))
        i = end
    if not found: return b, []
    for c in ch:
        if c[:4] == b'VP8X': c[8] &= ~0x0C & 0xFF   # clear the EXIF (0x08) and XMP (0x04) flags
    body = b'WEBP' + b''.join(bytes(c) for c in ch)
    return b'RIFF' + struct.pack('<I', len(body)) + body, found


def jpeg(b):
    if b[:2] != b'\xff\xd8': return b, []
    out, i, found = [b[:2]], 2, []
    while i + 4 <= len(b):
        if b[i] != 0xFF: break
        m = b[i + 1]
        if m == 0xDA or m == 0xD9: out.append(b[i:]); break   # start of scan: the rest is image data
        n = struct.unpack('>H', b[i + 2:i + 4])[0]; seg = b[i:i + 2 + n]
        if m == 0xE1 or m == 0xED or m == 0xFE: found.append({0xE1: 'APP1', 0xED: 'APP13', 0xFE: 'COM'}[m])
        else: out.append(seg)
        i += 2 + n
    return b''.join(out), found


def pixels(p):
    from PIL import Image
    im = Image.open(p); im.load(); return im.mode, im.size, im.tobytes()


def main(a):
    strip = '--strip' in a; files = [x for x in a if not x.startswith('--')]
    if not files:
        files = [f for f in subprocess.run(['git', '-C', R, 'ls-files'], capture_output=True, text=True).stdout.split('\n')
                 if f.lower().endswith(('.png', '.webp', '.jpg', '.jpeg'))]
    bad = 0
    for f in files:
        p = os.path.join(R, f); b = open(p, 'rb').read(); ext = f.lower().rsplit('.', 1)[-1]
        nb, found = (png if ext == 'png' else webp if ext == 'webp' else jpeg)(b)
        if not found: continue
        bad += 1; print(f'{f}: {",".join(sorted(set(found)))}')
        if strip:
            before = pixels(p); open(p, 'wb').write(nb); after = pixels(p)
            if before != after: open(p, 'wb').write(b); print(f'  PIXELS DIFFER — restored {f}'); sys.exit(2)
    print(f'image metadata: {bad} file(s) {"stripped (pixels identical)" if strip else "with metadata"} of {len(files)}')
    return 0 if (strip or bad == 0) else 1


if __name__ == '__main__': sys.exit(main(sys.argv[1:]))
