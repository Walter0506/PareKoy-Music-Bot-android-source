#!/usr/bin/env python3
"""0.14: compares lyrics_py.py's JSON (Python 3.3's own code) with LyCompare's (the app's code)."""
import glob, json, os, sys
d = sys.argv[1]
ok = bad = 0
for pf in sorted(glob.glob(os.path.join(d, "py_*.json"))):
    jf = pf.replace("py_", "java_")
    p = json.load(open(pf, encoding="utf-8")); j = json.load(open(jf, encoding="utf-8"))
    diffs = [k for k in ("artist", "title", "found", "logs") if p[k] != j[k]]
    srcs = [(n, len(t)) for n, t in p["found"]]
    if diffs:
        bad += 1
        print(f"DIFF {p['query']!r}: {diffs}")
        for k in diffs:
            print("   py  :", json.dumps(p[k], ensure_ascii=False)[:400])
            print("   java:", json.dumps(j[k], ensure_ascii=False)[:400])
    else:
        ok += 1
        print(f"SAME {p['query']!r}: artist={p['artist']!r} title={p['title']!r} sources={srcs}")
print(f"{ok} same, {bad} different")
