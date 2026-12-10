#!/usr/bin/env python3
"""0.12: presets, Reset All, rs and a restart, heard on the TeamTalk server (ten tones through the bot).
Usage: eqlive_analyze.py <live.wav> <restart.wav>
Each part is compared with the flat part after Reset All, next to what the equalizer's math says."""
import sys, wave
import numpy as np

FREQS = [31.25, 62.5, 125, 250, 500, 1000, 2000, 4000, 8000, 16000]
LAB = ["31Hz", "62Hz", "125Hz", "250Hz", "500Hz", "1kHz", "2kHz", "4kHz", "8kHz", "16kHz"]
PRESETS = {"Bass Boost": [6.0, 5.0, 4.0, 3.0, 1.0, 0.0, 0.0, 0.0, 0.0, 0.0],
           "Treble Boost": [0.0, 0.0, 0.0, 0.0, 0.0, 1.0, 2.0, 3.0, 4.0, 5.0]}
C4 = [0.0] * 7 + [12.0, 0.0, 0.0]


def load(p):
    w = wave.open(p)
    x = np.frombuffer(w.readframes(w.getnframes()), dtype=np.int16).astype(np.float64)
    if w.getnchannels() == 2:
        x = x.reshape(-1, 2).mean(axis=1)
    return x, w.getframerate()


def tones(x, rate, t0, t1):
    seg = x[int(t0 * rate):int(t1 * rate)]
    win = np.hanning(len(seg))
    sp = np.abs(np.fft.rfft(seg * win)) ** 2 / win.sum() ** 2   # the same scale for any length
    f = np.fft.rfftfreq(len(seg), 1 / rate)
    return np.array([10 * np.log10(sp[(f > fr * 0.97) & (f < fr * 1.03)].sum() + 1e-9) for fr in FREQS])


def expected(levels):
    tot = np.zeros(10)
    for i, g in enumerate(levels):
        if g == 0:
            continue
        w0 = 2 * np.pi * FREQS[i] / 48000; c, s = np.cos(w0), np.sin(w0)
        al = s * np.sinh(np.log(2) / 2 * w0 / s); A = 10 ** (g / 40)
        b = [1 + al * A, -2 * c, 1 - al * A]; a = [1 + al / A, -2 * c, 1 - al / A]
        for k, fr in enumerate(FREQS):
            z = np.exp(-1j * 2 * np.pi * fr / 48000)
            tot[k] += 20 * np.log10(abs((b[0] + b[1] * z + b[2] * z * z) / (a[0] + a[1] * z + a[2] * z * z)))
    if any(levels):
        tot += 20 * np.log10(1 / 0.95)
    return tot


x, rate = load(sys.argv[1])
ref = tones(x, rate, 45, 49.5)
parts = [("Custom, 4kHz +12", x, 9, 17, C4), ("Bass Boost preset", x, 21, 25.5, PRESETS["Bass Boost"]),
         ("Treble Boost preset", x, 29, 33.5, PRESETS["Treble Boost"]),
         ("back to Custom (4kHz +12 kept)", x, 37, 41.5, C4), ("Reset All", x, 45, 49.5, [0.0] * 10),
         ("4kHz +12 again, before rs", x, 53, 59.5, C4), ("after rs: the last 8 s of the recording, after the bot reconnected", x, len(x) / rate - 8.5, len(x) / rate - 0.5, C4)]
if len(sys.argv) > 2:
    y, r2 = load(sys.argv[2])
    parts.append(("after a restart (settings loaded from the file)", y, 8, 20, C4))
for name, sig, t0, t1, lv in parts:
    m = tones(sig, rate, t0, t1) - ref
    e = expected(lv)
    print(f"{name} ({t0:.1f}-{t1:.1f} s):")
    print("   heard: " + " ".join(f"{LAB[i]} {m[i]:+.1f}" for i in range(10)))
    print("   math : " + " ".join(f"{LAB[i]} {e[i]:+.1f}" for i in range(10)))
