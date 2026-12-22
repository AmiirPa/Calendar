#!/usr/bin/env python3
"""v13.1.2 vector art → res/drawable/art_*.xml (Android VectorDrawable) + assets/licenses12/vector_art.tsv.
Original drawings made for Nojum (no third-party artwork). Paths use only absolute M/L/Q/C/Z, white fills tinted by the theme
(root android:tint="?android:attr/colorControlNormal"; in-app the G2 renderer re-tints with the M3 role colours: paths named «accent»
get the accent role, the rest the base role with their fillAlpha). Rings are outer+inner contours of opposite direction (non-zero).
Run from the repo root: python3 tools/art/build_vectors.py"""
import math, os
R = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
def f(v): return ("%.2f" % v).rstrip("0").rstrip(".")
def circ(cx, cy, r, ccw=False):
    k = .5523 * r; pts = [(cx + r, cy), (cx, cy + r), (cx - r, cy), (cx, cy - r)]
    if ccw: pts = [pts[0], pts[3], pts[2], pts[1]]
    d = f"M{f(pts[0][0])},{f(pts[0][1])}"
    for i in range(4):
        a, b = pts[i], pts[(i + 1) % 4]
        # control points: tangent directions
        def tan(p, nxt):
            dx, dy = p[0] - cx, p[1] - cy; tx, ty = -dy / r, dx / r
            if (nxt[0] - p[0]) * tx + (nxt[1] - p[1]) * ty < 0: tx, ty = -tx, -ty
            return tx, ty
        t1 = tan(a, b); t2 = tan(b, a)
        d += f"C{f(a[0] + t1[0] * k)},{f(a[1] + t1[1] * k)},{f(b[0] + t2[0] * k)},{f(b[1] + t2[1] * k)},{f(b[0])},{f(b[1])}"
    return d + "Z"
def ring(cx, cy, r, w): return circ(cx, cy, r) + circ(cx, cy, r - w, True)
def rr(x, y, w, h, r, ccw=False):
    p = [f"M{f(x + r)},{f(y)}", f"L{f(x + w - r)},{f(y)}", f"Q{f(x + w)},{f(y)},{f(x + w)},{f(y + r)}", f"L{f(x + w)},{f(y + h - r)}",
         f"Q{f(x + w)},{f(y + h)},{f(x + w - r)},{f(y + h)}", f"L{f(x + r)},{f(y + h)}", f"Q{f(x)},{f(y + h)},{f(x)},{f(y + h - r)}", f"L{f(x)},{f(y + r)}", f"Q{f(x)},{f(y)},{f(x + r)},{f(y)}Z"]
    if not ccw: return "".join(p)
    return (f"M{f(x + r)},{f(y)}Q{f(x)},{f(y)},{f(x)},{f(y + r)}L{f(x)},{f(y + h - r)}Q{f(x)},{f(y + h)},{f(x + r)},{f(y + h)}L{f(x + w - r)},{f(y + h)}"
            f"Q{f(x + w)},{f(y + h)},{f(x + w)},{f(y + h - r)}L{f(x + w)},{f(y + r)}Q{f(x + w)},{f(y)},{f(x + w - r)},{f(y)}Z")
def star(cx, cy, r, n=4):
    pts = []
    for i in range(2 * n):
        a = math.pi * i / n - math.pi / 2; rr_ = r if i % 2 == 0 else r * .38
        pts.append((cx + rr_ * math.cos(a), cy + rr_ * math.sin(a)))
    return "M" + "L".join(f"{f(x)},{f(y)}" for x, y in pts) + "Z"
def crescent(cx, cy, r, off):
    return circ(cx, cy, r) + circ(cx + off, cy - off * .35, r * .86, True)
ART = {  # name: (mirror, purpose, [(role, alpha, pathData)])
 "art_calendar": (False, "calendar / empty occasions", [
    ("base", .22, rr(18, 12, 60, 46, 8)), ("accent", 1, rr(18, 12, 60, 13, 6)), ("base", .9, rr(30, 6, 5, 12, 2.5) + rr(61, 6, 5, 12, 2.5)),
    ("base", .55, "".join(rr(26 + 12 * i, 31 + 10 * j, 7, 6, 1.5) for i in range(4) for j in range(2) if not (i == 2 and j == 1))), ("accent", 1, star(53.5, 44, 6))]),
 "art_mosque": (False, "prayer times header", [
    ("base", .25, "M14,58L82,58L82,62L14,62Z"), ("base", .55, "M30,58L30,40Q30,22,48,16Q66,22,66,40L66,58Z"), ("accent", 1, "M46.5,16L46.5,8L49.5,8L49.5,16Z" + crescent(48, 6, 3, 1.6)),
    ("base", .85, "M72,58L72,22L76,16L80,22L80,58Z" + "M16,58L16,22L20,16L24,22L24,58Z"), ("base", .2, "M42,58L42,46Q48,38,54,46L54,58Z")]),
 "art_sky": (False, "sky / night empty state", [
    ("base", .18, "M10,40Q48,18,86,40Q48,30,10,40Z"), ("accent", 1, crescent(36, 32, 15, 7)), ("base", .9, star(66, 16, 6) + star(78, 38, 4) + star(56, 48, 3.2)), ("base", .5, circ(20, 14, 1.6) + circ(86, 12, 1.4) + circ(70, 56, 1.4))]),
 "art_compass": (False, "qibla / compass tools", [
    ("base", .25, circ(48, 32, 27)), ("base", .85, ring(48, 32, 27, 3.5)), ("accent", 1, "M48,10L53,32L48,34L43,32Z"), ("base", .55, "M48,54L43,32L48,30L53,32Z"), ("base", 1, circ(48, 32, 3))]),
 "art_weather": (False, "weather header", [
    ("accent", 1, circ(36, 24, 12)), ("accent", .45, "".join(rr(34.5 + 18 * math.cos(a) - 1.5, 22.5 + 18 * math.sin(a) - 1.5, 3, 3, 1.5) for a in [i * math.pi / 4 for i in range(8)] if math.sin(a) < .5)),
    ("base", .92, "M30,54Q20,54,20,46Q20,38,29,38Q32,28,44,28Q56,28,59,38Q72,36,74,46Q74,54,64,54Z")]),
 "art_book": (False, "Quran / prayers", [
    ("base", .3, "M10,52L48,58L86,52L86,14L48,20L10,14Z"), ("base", .9, "M14,48L46,53L46,22L14,17Z" + "M82,48L50,53L50,22L82,17Z"), ("accent", 1, "M47,20L49,20L49,58L47,58Z"),
    ("base", .35, "M19,26L41,29.5L41,31.5L19,28Z" + "M19,34L41,37.5L41,39.5L19,36Z" + "M77,26L55,29.5L55,31.5L77,28Z" + "M77,34L55,37.5L55,39.5L77,36Z")]),
 "art_notes": (True, "notes / to-do empty state", [
    ("base", .25, rr(22, 8, 44, 52, 6)), ("base", .55, rr(30, 20, 28, 3, 1.5) + rr(30, 30, 28, 3, 1.5) + rr(30, 40, 18, 3, 1.5)), ("accent", 1, "M60,50L78,22L84,26L66,54L58,58Z"), ("base", .9, "M78,22L80,19Q82,17,84,19L86,21Q87,23,85,25L84,26Z")]),
 "art_search": (True, "search with no results", [
    ("base", .2, circ(42, 28, 20)), ("base", .9, ring(42, 28, 20, 4)), ("accent", 1, "M56,42L60,38L80,58L76,62Z"), ("base", .45, rr(32, 26, 20, 4, 2))]),
 "art_settings": (False, "settings header", [
    ("base", .9, "".join(rr(48 + 21 * math.cos(a) - 4, 32 + 21 * math.sin(a) - 4, 8, 8, 2) for a in [i * math.pi / 4 for i in range(8)]) + ring(48, 32, 19, 6)), ("accent", 1, circ(48, 32, 7)), ("base", .2, circ(48, 32, 13))]),
}
def xml(name, mirror, paths):
    out = ['<?xml version="1.0" encoding="utf-8"?>', f'<!-- Nojum vector art (original, see assets/licenses12/vector_art.tsv). Generated by tools/art/build_vectors.py -->',
           '<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="96dp" android:height="64dp"',
           '    android:viewportWidth="96" android:viewportHeight="64" android:tint="?android:attr/colorControlNormal"' + (' android:autoMirrored="true"' if mirror else '') + '>']
    for role, a, d in paths:
        out.append(f'    <path android:name="{role}" android:fillColor="#FFFFFFFF"' + (f' android:fillAlpha="{f(a)}"' if a < 1 else '') + f' android:pathData="{d}"/>')
    return "\n".join(out + ["</vector>", ""])
def main():
    lic = ["# Nojum vector art: name\tfile\tpaths\tbytes\tautoMirrored\tpurpose\tauthor\tlicence",
           "# All drawings are original work made for this app (no third-party artwork); same licence as the app source."]
    for n, (mir, purpose, paths) in ART.items():
        s = xml(n, mir, paths); p = f"{R}/res/drawable/{n}.xml"; open(p, "w").write(s)
        lic.append(f"{n}\tres/drawable/{n}.xml\t{len(paths)}\t{len(s.encode())}\t{str(mir).lower()}\t{purpose}\tNojum project\toriginal work (app licence)")
    open(f"{R}/assets/licenses12/vector_art.tsv", "w").write("\n".join(lic) + "\n"); print(f"{len(ART)} drawables")
if __name__ == "__main__": main()
