#!/usr/bin/env python3
"""0.10/0.11 crossfade check on what the tester heard.

usage: xfcheck.py <tag> [freq ...]
Reads /tmp/t12/<tag>.A.log (LEVEL lines: samples per second the tester received) and
/tmp/t12/<tag>.wav (the bot's stream as received). Prints:
- seconds where fewer than 47000 samples arrived after audio had started (gaps / dead air),
- for each test tone frequency, its level every half second (Goertzel), so a crossfade shows
  as one tone going down while the next goes up, at the same time.
"""
import math, re, struct, sys

tag = sys.argv[1]
freqs = [float(f) for f in sys.argv[2:]] or [440.0, 660.0, 880.0, 550.0]

levels = []
for line in open(f"/tmp/t12/{tag}.A.log", errors="replace"):
    m = re.match(r"\s*([\d.]+) LEVEL samples=(\d+)", line)
    if m:
        levels.append((float(m.group(1)), int(m.group(2))))
started = False
last_audio = None
short = []
prev_n = 0
for t, n in levels:
    # the first second of each start of playback is partial: not a gap
    if started and n < 46000 and prev_n > 0:
        short.append((t, n))
    if n > 0:
        started = True
        last_audio = t
    prev_n = n
# a short second after the last audio is the end of playback, not a gap
gaps = [(t, n) for t, n in short if last_audio is not None and t < last_audio]
print(f"seconds with audio: {sum(1 for _, n in levels if n > 0)}; gaps before the end: {len(gaps)}")
for t, n in gaps:
    print(f"  GAP at {t:.0f}s: {n} samples")

raw = open(f"/tmp/t12/{tag}.wav", "rb").read()[44:]
# the test channel is 48 kHz mono
n = len(raw) // 2
mono = struct.unpack("<" + "h" * n, raw[: n * 2])
rate = 48000
win = rate // 2

def goertzel(x, f):
    k = 2 * math.cos(2 * math.pi * f / rate)
    s1 = s2 = 0.0
    for v in x:
        s0 = v + k * s1 - s2
        s2, s1 = s1, s0
    p = s1 * s1 + s2 * s2 - k * s1 * s2
    return math.sqrt(max(p, 0)) / (len(x) / 2)

print("t(s, of received audio) " + " ".join(f"{int(f):>6}" for f in freqs))
rows = []
for i in range(0, n - win + 1, win):
    seg = mono[i:i + win]
    amps = [goertzel(seg, f) for f in freqs]
    rows.append((i / rate, amps))
prev = None
for t, amps in rows:
    on = tuple(a > 300 for a in amps)
    both = sum(on) >= 2
    # print every row where more than one tone is heard, plus changes
    if both or on != prev:
        print(f"{t:7.1f} " + " ".join(f"{a:6.0f}" for a in amps) + ("  <- overlap" if both else ""))
    prev = on
print(f"received audio total: {n / rate:.1f}s")
