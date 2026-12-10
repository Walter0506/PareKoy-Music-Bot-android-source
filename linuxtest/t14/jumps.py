#!/usr/bin/env python3
"""0.14: reads chirp.py's output and lists every place where the song position doesn't move on by
the expected half second (a skip forward, a repeat, or silence). usage: chirp.py f.wav | jumps.py rising|falling"""
import re, sys
mode = sys.argv[1]
prev = None; n = 0; bad = 0
for line in sys.stdin:
    m = re.match(r"\s*([\d.]+)s\s+([\d.]+) Hz \(rising\s+(-?[\d.]+)s / falling\s+(-?[\d.]+)s\)", line)
    if not m:
        print("  ", line.rstrip()); prev = None; continue
    t = float(m.group(1)); p = float(m.group(3) if mode == "rising" else m.group(4))
    n += 1
    if prev is not None and abs((p - prev[1]) - (t - prev[0])) > 0.15:
        bad += 1
        print(f"  jump at {t:.1f}s of the recording: position {prev[1]:.1f}s -> {p:.1f}s")
    prev = (t, p)
print(f"{n} half-second steps read, {bad} jumps")
