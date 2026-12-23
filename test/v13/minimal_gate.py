#!/usr/bin/env python3
"""Minimal-look gate (replaces the occasion hero_gate, whose scenes were deleted).

1. The removed looks stay removed: no source references OccasionFx, SeasonFx, BackdropView, DynamicColor, VecArt, Starfield,
   AstralArt, the occasion scenes, Theme.dynamicPalette / useDynamic, and no res/drawable/art_*.xml is left.
2. No backend can draw a gradient, a shadow or a glow: AndroidG2 / AwtG2 hold no LinearGradient / RadialGradient / GradientPaint /
   BlurMaskFilter / setShadowLayer, no G2 implementation overrides gradRRect / gradStrokeRRect / radial with a shader, and the G2
   interface defaults are flat (gradRRect → rrect, radial → circle or nothing, shadowRRect → {}, glowText → text).
3. Palette contrast (M3.Min, light and dark): every text role >= 4.5:1 on the page and on every container it is drawn on,
   accent text / on-accent >= 4.5:1, control outline >= 3:1.
Exit 1 on any failure.
"""
import os, re, sys

N = os.environ.get("NJ_ROOT") or os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))
S = os.path.join(N, "src", "main", "java", "ir", "nojum", "calendar")
fails = []

def kt_files(*roots):
    for r in roots:
        for d, _, fs in os.walk(r):
            for f in fs:
                if f.endswith(".kt"): yield os.path.join(d, f)

# ---- 1. removed looks
GONE = ["OccasionFx", "SeasonFx", "BackdropView", "DynamicColor", "VecArt", "Starfield", "AstralArt", "SceneNowruz", "SceneYalda",
        "SceneMourning", "OccArt", "dynamicPalette", "useDynamic", "CLEAN_INDIGO"]
for f in kt_files(os.path.join(N, "src"), os.path.join(N, "test")):
    if f.endswith("minimal_gate.py"): continue
    txt = open(f, encoding="utf-8").read()
    for w in GONE:
        if re.search(r"\b" + w + r"\b", txt): fails.append(f"removed look still referenced: {w} in {os.path.relpath(f, N)}")
art = [f for f in os.listdir(os.path.join(N, "res", "drawable")) if f.startswith("art_")] if os.path.isdir(os.path.join(N, "res", "drawable")) else []
if art: fails.append(f"vector art left in res/drawable: {art}")

# ---- 2. no gradient / shadow / glow primitive in any backend
BACK = [os.path.join(S, "app", "AndroidG2.kt"), os.path.join(N, "test", "F", "AwtG2.kt")]
for f in BACK:
    txt = open(f, encoding="utf-8").read()
    for w in ["LinearGradient", "RadialGradient", "GradientPaint", "BlurMaskFilter", "setShadowLayer", "SweepGradient"]:
        if w in txt: fails.append(f"{os.path.relpath(f, N)} still uses {w}")
for f in kt_files(os.path.join(N, "src"), os.path.join(N, "test")):
    txt = open(f, encoding="utf-8").read()
    for m in re.finditer(r"override fun (gradRRect|gradStrokeRRect|radial|shadowRRect|glowText)\([^)]*\)[^\n]*", txt):
        body = m.group(0)
        # adapters (colour remapping that delegates to the wrapped G2) and counters are allowed; a shader is not
        if re.search(r"Shader|Gradient|Paint\(", body): fails.append(f"{os.path.relpath(f, N)} overrides {m.group(1)} with a shader")
g2 = open(os.path.join(S, "gfx", "ui", "G2.kt"), encoding="utf-8").read()
def default_of(name):
    m = re.search(r"\n    fun " + name + r"\([^\n]*", g2)
    return m.group(0) if m else ""
if "rrect(" not in g2[g2.find("fun gradRRect("):g2.find("fun gradStrokeRRect(")]: fails.append("G2.gradRRect default is not a flat rrect")
if "circle(" not in g2[g2.find("fun radial("):g2.find("fun shadowRRect(")]: fails.append("G2.radial default is not a flat circle")
if not default_of("shadowRRect").rstrip().endswith("{}"): fails.append("G2.shadowRRect is not a no-op")
if "= text(" not in default_of("glowText"): fails.append("G2.glowText does not fall back to plain text")

# call-site census (informational: every one of these now draws flat / nothing)
census = {}
for f in kt_files(S):
    txt = open(f, encoding="utf-8").read()
    for w in ["gradRRect", "gradStrokeRRect", "radial", "shadowRRect", "glowText"]:
        census[w] = census.get(w, 0) + len(re.findall(r"\." + w + r"\(", txt))

# ---- 3. palette contrast
m3 = open(os.path.join(S, "gfx", "ui", "M3.kt"), encoding="utf-8").read()
P = {k: int(v, 16) & 0xFFFFFF for k, v in re.findall(r"const val (\w+) = 0x([0-9A-Fa-f]{8})\.toInt\(\)", m3[m3.find("object Min"):m3.find("class Scheme")])}
def lum(c):
    def ch(x):
        x /= 255.0
        return x / 12.92 if x <= .03928 else ((x + .055) / 1.055) ** 2.4
    return .2126 * ch((c >> 16) & 255) + .7152 * ch((c >> 8) & 255) + .0722 * ch(c & 255)
def cr(a, b):
    la, lb = sorted([lum(a), lum(b)], reverse=True)
    return (la + .05) / (lb + .05)
WHITE = 0xFFFFFF
checked = 0
for t, nm in (("L", "light"), ("D", "dark")):
    surfaces = [f"BG_{t}", f"C1_{t}", f"C2_{t}", f"C3_{t}", f"C4_{t}"]
    pairs = [(f"{ink}_{t}", s, 4.5) for ink in ("INK", "INK2", "INK3") for s in surfaces]
    pairs += [(f"ACCENT_{t}", f"BG_{t}", 4.5), (f"ACCENT_{t}", f"C1_{t}", 4.5), (f"RED_{t}", f"BG_{t}", 4.5), (f"RED_{t}", f"C1_{t}", 4.5),
              (f"ON_TINT_{t}", f"TINT_{t}", 4.5), (f"ON_RED_C_{t}", f"RED_C_{t}", 4.5), (f"GREEN_{t}", f"BG_{t}", 4.5), (f"SUN_{t}", f"BG_{t}", 4.5),
              (f"OUTLINE_{t}", f"BG_{t}", 3.0)]
    pairs += [("ON_ACCENT_D", "ACCENT_D", 4.5)] if t == "D" else [("WHITE", "ACCENT_L", 4.5)]
    # «سبک منوی پایین»: accent icon/label on the capsule and dock fills (light C3, dark C4) and on the flat bars (page colour)
    pairs += [(f"ACCENT_{t}", f"C3_{t}", 4.5), (f"ACCENT_{t}", f"C4_{t}", 4.5), (f"INK2_{t}", f"C3_{t}", 4.5), (f"INK2_{t}", f"C4_{t}", 4.5)]
    for a, b, need in pairs:
        ca = WHITE if a == "WHITE" else P.get(a); cb = P.get(b)
        if ca is None or cb is None: fails.append(f"palette token missing: {a if ca is None else b}"); continue
        r = cr(ca, cb); checked += 1
        if r < need: fails.append(f"contrast {nm}: {a} on {b} = {r:.2f} < {need}")

print(f"minimal gate: removed-look refs/backends/defaults checked; palette pairs {checked}; flat call sites {census}")
for f in fails: print("FAIL", f)
print("minimal gate:", "PASS" if not fails else f"FAIL ({len(fails)})")
sys.exit(1 if fails else 0)
