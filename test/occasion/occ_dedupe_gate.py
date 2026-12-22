#!/usr/bin/env python3
"""v13.1.4 duplicate-occasion gate (owner report «تکراری»). Exit 0 = PASS.
 1. events.json: no two fixed occasions of one day share a semantic key (tools/occ/occnorm.py).
 2. occ_extra + occ_research: same-day rows with the same key are counted (informational: the runtime shows each once; rows of
    different years stay apart), and no two rows of one day with the same key AND the same year are left in the data.
 3. With --kotlin <classes dir + cal.jar classpath>: cal/OccNorm.kt gives the same key as the Python twin for every title."""
import collections, gzip, json, os, subprocess, sys
R = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
sys.path.insert(0, os.path.join(R, "tools", "occ")); from occnorm import key
CAL = {"solar": 0, "hijri": 1, "gregorian": 2}
fail = []
ev = json.load(open(f"{R}/assets/cal/events.json", encoding="utf-8"))["events"]
day = collections.defaultdict(list)
for e in ev:
    if e.get("rule") == "fixed": day[(CAL.get(e["calendar"], 9), e["month"], e["day"])].append(e["title"])
for k, ts in day.items():
    c = collections.Counter(key(t) for t in ts)
    fail += [f"events.json {k}: {[t for t in ts if key(t) == kk]}" for kk, n in c.items() if n > 1]
titles = [e["title"] for e in ev]
ex = collections.defaultdict(list)
for l in gzip.open(f"{R}/assets/v121/occ_extra.tsv.gz", "rt", encoding="utf-8"):
    p = l.rstrip("\n").split("\t")
    if l.startswith("#") or len(p) < 9 or not p[1].isdigit(): continue
    t = p[8].split("\n")[0].strip(); titles.append(t); ex[(int(p[1]), int(p[3]), int(p[4]))].append((p[2], t))
for l in open(f"{R}/assets/v121/occ_research.tsv", encoding="utf-8"):
    p = l.rstrip("\n").split("\t")
    if l.startswith("#") or len(p) < 9: continue
    titles.append(p[8].strip()); ex[(int(p[1]), int(p[3]), int(p[4]))].append((p[2], p[8].strip()))
merged = 0
for k, rows in ex.items():
    ok = {key(t) for t in day.get(k, [])}
    seen = set()
    for yr, t in rows:
        kk = key(t)
        if kk in ok or kk in seen: merged += 1
        if (yr, kk) in seen: fail.append(f"occ data {k}: «{t}» (year {yr}) twice — run tools/occ/dedupe_data.py")
        seen.add(kk); seen.add((yr, kk))
print(f"same-day same-meaning supplementary rows the runtime merge hides: {merged}")
if "--kotlin" in sys.argv:
    cp = sys.argv[sys.argv.index("--kotlin") + 1]; uniq = sorted(set(titles))
    r = subprocess.run(["java", "-cp", cp, "ir.nojum.calendar.test.occ.OccNormKeys"], input="\n".join(uniq).encode("utf-8"), capture_output=True)
    kt = dict(l.split("\t", 1) for l in r.stdout.decode("utf-8").split("\n") if "\t" in l)
    bad = [t for t in uniq if kt.get(t) != key(t)]
    print(f"Kotlin/Python key agreement: {len(uniq) - len(bad)}/{len(uniq)}")
    fail += [f"key mismatch «{t}»: kt «{kt.get(t)}» py «{key(t)}»" for t in bad[:20]]
    if not kt: fail.append("Kotlin key run produced nothing: " + r.stderr.decode()[:300])
for f in fail[:40]: print("FAIL", f)
print("occ_dedupe_gate:", "FAIL" if fail else "PASS"); sys.exit(1 if fail else 0)
