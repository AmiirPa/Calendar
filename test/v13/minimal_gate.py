#!/usr/bin/env python3
"""Minimal-look gate (replaces the occasion hero_gate, whose scenes were deleted).

1. The removed looks stay removed: no source references OccasionFx, SeasonFx, BackdropView, DynamicColor, VecArt, Starfield,
   AstralArt, the occasion scenes, Theme.dynamicPalette / useDynamic, and no res/drawable/art_*.xml is left.
2. No backend can draw a gradient, a shadow or a glow outside its one "nav-glass" block (the «سبک منوی پایین» glass looks 4–7),
   whose primitives (shade / halo / glass / backdrop) only BottomNav calls (NojumApp brackets the page with the capture): AndroidG2 / AwtG2 hold no LinearGradient / RadialGradient / GradientPaint /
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

# ---- 2. no gradient / shadow / glow primitive in any backend — except the «سبک منوی پایین» glass looks (BottomNav 4–7, owner's
# request Dec 2026): each backend may hold ONE block between "// >>> nav-glass" and "// <<< nav-glass" with the gradient / glow / blur
# those looks need, and only BottomNav (plus NojumApp's backdrop capture around the page) may call those primitives.
NAVG = re.compile(r"// >>> nav-glass.*?// <<< nav-glass", re.S)
def strip_navglass(txt, rel):
    opens, closes = txt.count("// >>> nav-glass"), txt.count("// <<< nav-glass")
    if opens != closes or opens > 1: fails.append(f"{rel}: unbalanced or repeated nav-glass block ({opens} open, {closes} close)")
    return NAVG.sub("", txt), "".join(NAVG.findall(txt))
BACK = [os.path.join(S, "app", "AndroidG2.kt"), os.path.join(N, "test", "F", "AwtG2.kt")]
SHADERS = ["LinearGradient", "RadialGradient", "GradientPaint", "BlurMaskFilter", "setShadowLayer", "SweepGradient"]
for f in BACK:
    rel = os.path.relpath(f, N); txt, blk = strip_navglass(open(f, encoding="utf-8").read(), rel)
    for w in SHADERS:
        if w in txt: fails.append(f"{rel} uses {w} outside its nav-glass block")
    # inside the block: only the glass primitives may be defined (no gradRRect / radial / shadowRRect / glowText override sneaks in)
    for m in re.finditer(r"override fun (\w+)\(", blk):
        if m.group(1) not in ("shade", "halo", "backdropBegin", "backdropEnd", "glass"): fails.append(f"{rel}: nav-glass block overrides {m.group(1)}")
    if "BlurMaskFilter" in blk or "setShadowLayer" in blk: fails.append(f"{rel}: nav-glass block uses a shadow / mask blur")
for f in kt_files(os.path.join(N, "src"), os.path.join(N, "test")):
    rel = os.path.relpath(f, N); txt, _ = strip_navglass(open(f, encoding="utf-8").read(), rel)
    for m in re.finditer(r"override fun (gradRRect|gradStrokeRRect|radial|shadowRRect|glowText|shade|halo|glass|backdropBegin)\([^)]*\)[^\n]*", txt):
        body = m.group(0)
        # adapters (colour remapping that delegates to the wrapped G2) and counters are allowed; a shader is not
        if re.search(r"Shader|Gradient|Paint\(|RenderEffect|RenderNode", body): fails.append(f"{rel} overrides {m.group(1)} with a shader outside nav-glass")
# who may call the glass primitives: BottomNav (Widgets.kt) draws them; NojumApp (App.kt) brackets the page with the backdrop capture;
# the colour adapters only delegate (b.x(...)). Anything else (a card, a screen, a widget) using them is a failure.
GLASS_CALL = re.compile(r"(?<![\w.])(?!GlassCard\.)(\w+)\.(shade|halo|glass|backdropBegin|backdropEnd)\(")
glass_calls = 0
for f in kt_files(S):
    rel = os.path.relpath(f, N); txt = open(f, encoding="utf-8").read(); txt_nb, _ = strip_navglass(txt, rel)
    bn = None
    if f.endswith(os.path.join("gfx", "ui", "Widgets.kt")):
        a = txt_nb.find("class BottomNav("); b2 = txt_nb.find("\nclass ", a + 1)
        bn = (a, b2 if b2 > 0 else len(txt_nb))
    for m in GLASS_CALL.finditer(txt_nb):
        recv, fn = m.group(1), m.group(2)
        if recv == "GlassCard": continue
        line = txt_nb[txt_nb.rfind("\n", 0, m.start()) + 1: txt_nb.find("\n", m.start())]
        if recv == "b" and re.search(r"override fun " + fn + r"\(", line): continue   # adapter delegation
        glass_calls += 1
        if bn and bn[0] <= m.start() < bn[1]: continue
        if f.endswith(os.path.join("gfx", "ui", "App.kt")) and fn in ("backdropBegin", "backdropEnd"): continue
        fails.append(f"glass primitive {fn} called outside the bottom bar: {rel}: {line.strip()[:100]}")
if glass_calls == 0: fails.append("no glass primitive call found at all (BottomNav looks 4–7 missing?)")
g2 = open(os.path.join(S, "gfx", "ui", "G2.kt"), encoding="utf-8").read()
def default_of(name):
    m = re.search(r"\n    fun " + name + r"\([^\n]*", g2)
    return m.group(0) if m else ""
if "rrect(" not in g2[g2.find("fun gradRRect("):g2.find("fun gradStrokeRRect(")]: fails.append("G2.gradRRect default is not a flat rrect")
if "circle(" not in g2[g2.find("fun radial("):g2.find("fun shadowRRect(")]: fails.append("G2.radial default is not a flat circle")
if not default_of("shadowRRect").rstrip().endswith("{}"): fails.append("G2.shadowRRect is not a no-op")
if "= text(" not in default_of("glowText"): fails.append("G2.glowText does not fall back to plain text")
# the glass primitives' interface defaults are honest and flat: one solid colour, no glow, no blur
seg = g2[g2.find("fun shade("):g2.find("fun halo(")]
if "fillPath(" not in seg or re.search(r"Gradient|Shader", seg): fails.append("G2.shade default is not one flat fill")
if not default_of("halo").rstrip().endswith("{}"): fails.append("G2.halo default is not a no-op")
if not default_of("backdropBegin").rstrip().endswith("= false"): fails.append("G2.backdropBegin default does not report false")
if not default_of("glass").rstrip().endswith("= false"): fails.append("G2.glass default does not report false")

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

# «سبک منوی پایین» glass looks: the bar is its tint at glassAlpha (over a real blur) or at the solid fallback alpha, composited over
# whatever the page shows under it (page colour or any container), then a white sheen (worst case: its full top alpha, which only
# lightens). Inactive inks (INK2 on looks 4–6, WARM_INK on the warm look 7) and the accent labels must stay >= 4.5:1 on every one of
# those composites; the active icon of look 5 (accent / ON_TINT in dark, on its tinted square + light cone) and of look 6 (on-accent on
# the accent circle under its white sheen) >= 3:1 (icons, no label).
W = open(os.path.join(S, "gfx", "ui", "Widgets.kt"), encoding="utf-8").read()
ga = re.search(r"fun glassAlpha\(dark: Boolean, warm: Boolean, blurred: Boolean\): Float = if \(!blurred\) ([.\d]+)f else if \(warm\) \(if \(dark\) ([.\d]+)f else ([.\d]+)f\) else \(if \(dark\) ([.\d]+)f else ([.\d]+)f\)", W)
def over(fg, a, bg):
    return (round(((fg >> 16) & 255) * a + ((bg >> 16) & 255) * (1 - a)) << 16) | (round(((fg >> 8) & 255) * a + ((bg >> 8) & 255) * (1 - a)) << 8) | round((fg & 255) * a + (bg & 255) * (1 - a))
glass_checked = 0; worst = {}
if not ga: fails.append("BottomNav.glassAlpha not found / changed shape — update minimal_gate's glass contrast check")
else:
    solid, wd, wl, nd, nl = (float(x) for x in ga.groups())
    for t, dark in (("L", False), ("D", True)):
        page = [P[f"{k}_{t}"] for k in ("BG", "C1", "C2", "C3", "C4")]
        sheen = .07 if dark else .45
        for warm in (False, True):
            tint = P.get(f"WARM_{t}" if warm else f"GLASS_{t}")
            if tint is None: fails.append(f"palette token missing: {'WARM' if warm else 'GLASS'}_{t}"); continue
            alphas = [solid, (wd if dark else wl) if warm else (nd if dark else nl)]
            bars = []
            for under in page:
                for a in alphas:
                    b0 = over(tint, a, under); bars += [b0, over(0xFFFFFF, sheen, b0)]
            looks = [7] if warm else [4, 5, 6]
            texts = [("WARM_INK_" + t, P.get("WARM_INK_" + t), 4.5), ("ACCENT_" + t, P[f"ACCENT_{t}"], 4.5)] if warm else \
                    [("INK2_" + t, P[f"INK2_{t}"], 4.5), ("ACCENT_" + t, P[f"ACCENT_{t}"], 4.5)]
            for name, ink, need in texts:
                if ink is None: fails.append(f"palette token missing: {name}"); continue
                r = min(cr(ink, b) for b in bars); glass_checked += 1; worst[f"{name}/{'warm' if warm else 'glass'}_{t}"] = round(r, 2)
                if r < need: fails.append(f"glass contrast looks {looks}: {name} on {'warm' if warm else 'neutral'} glass ({'dark' if dark else 'light'}) = {r:.2f} < {need}")
            if not warm:
                # look 5: active icon on the tinted square (accent .11 light / .18 dark) + cone (~.07 / .10 at the icon centre)
                act = P[f"ON_TINT_{t}"] if dark else P[f"ACCENT_{t}"]
                sq = [over(P[f"ACCENT_{t}"], (.18 if dark else .11) + (.10 if dark else .07), b) for b in bars]
                r = min(cr(act, b) for b in sq); glass_checked += 1; worst[f"look5-active_{t}"] = round(r, 2)
                if r < 3.0: fails.append(f"glass contrast look 5 ({'dark' if dark else 'light'}): active icon on its square = {r:.2f} < 3")
        # look 6: on-accent icon on the accent circle under a white sheen up to .22
        onacc = P["ON_ACCENT_D"] if dark else WHITE
        r = min(cr(onacc, over(0xFFFFFF, s_, P[f"ACCENT_{t}"])) for s_ in (0, .22)); glass_checked += 1; worst[f"look6-active_{t}"] = round(r, 2)
        if r < 3.0: fails.append(f"glass contrast look 6 ({'dark' if dark else 'light'}): on-accent icon on the circle = {r:.2f} < 3")
print(f"glass contrast (worst case over page / containers, blurred and solid, with sheen): {worst}")
checked += glass_checked

print(f"minimal gate: removed-look refs/backends/defaults checked; palette pairs {checked}; flat call sites {census}")
for f in fails: print("FAIL", f)
print("minimal gate:", "PASS" if not fails else f"FAIL ({len(fails)})")
sys.exit(1 if fails else 0)
