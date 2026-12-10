#!/usr/bin/env python3
"""0.12: reads what the listener heard on the TeamTalk server during the 'bands' plan (ten tones, one per
band, playing through the bot) and shows how much each band's tone went up or down against the flat part,
next to what the equalizer's math says it should be (including alimiter's +0.45 dB auto level)."""
import sys, wave
import numpy as np

wav = sys.argv[1]
w = wave.open(wav)
rate = w.getframerate()
x = np.frombuffer(w.readframes(w.getnframes()), dtype=np.int16).astype(np.float64)
if w.getnchannels() == 2:
    x = x.reshape(-1, 2).mean(axis=1)
FREQS = [31.25, 62.5, 125, 250, 500, 1000, 2000, 4000, 8000, 16000]
LAB = ["31Hz", "62Hz", "125Hz", "250Hz", "500Hz", "1kHz", "2kHz", "4kHz", "8kHz", "16kHz"]


def tones(t0, t1):
    seg = x[int(t0 * rate):int(t1 * rate)]
    n = len(seg)
    win = np.hanning(n)
    sp = np.abs(np.fft.rfft(seg * win)) ** 2 / win.sum() ** 2   # the same scale for any length
    f = np.fft.rfftfreq(n, 1 / rate)
    out = []
    for fr in FREQS:
        sel = (f > fr * 0.97) & (f < fr * 1.03)
        out.append(10 * np.log10(sp[sel].sum() + 1e-9))
    return np.array(out)


def peq(f0, g, fs=48000):
    w0 = 2 * np.pi * f0 / fs; c, s = np.cos(w0), np.sin(w0)
    al = s * np.sinh(np.log(2) / 2 * 1 * w0 / s); A = 10 ** (g / 40)
    b = [1 + al * A, -2 * c, 1 - al * A]; a = [1 + al / A, -2 * c, 1 - al / A]
    return b, a


def expected(levels):
    tot = np.zeros(10)
    for i, g in enumerate(levels):
        if g == 0:
            continue
        b, a = peq(FREQS[i], g)
        for k, fr in enumerate(FREQS):
            z = np.exp(-1j * 2 * np.pi * fr / 48000)
            tot[k] += 20 * np.log10(abs((b[0] + b[1] * z + b[2] * z * z) / (a[0] + a[1] * z + a[2] * z * z)))
    if any(levels):
        tot += 20 * np.log10(1 / 0.95)
    return tot


SEG = 8
ref = (tones(10 + 3, 10 + 7.5) + tones(10 + SEG * 21 + 3, 10 + SEG * 21 + 7.5)) / 2
print("flat levels of the ten tones (dB, relative): " + " ".join(f"{v - ref.max():+.1f}" for v in ref))
worst_target = 0
rows = []
for k in range(1, 21):
    band = (k - 1) % 10
    g = 12.0 if k <= 10 else -24.0
    lv = [0.0] * 10; lv[band] = g
    t = 10 + SEG * k
    m = tones(t + 3, t + 7.5) - ref
    e = expected(lv)
    worst_target = max(worst_target, abs(m[band] - e[band]))
    nb = [j for j in (band - 1, band + 1) if 0 <= j < 10]
    print(f"{LAB[band]:>5} {g:+5.0f} dB: that tone {m[band]:+6.1f} dB (math says {e[band]:+6.1f}); "
          + "; ".join(f"{LAB[j]} {m[j]:+5.1f} (math {e[j]:+5.1f})" for j in nb)
          + f"; farthest other tone moved {max(abs(m[j] - e[j]) for j in range(10) if j != band):.1f} dB from the math")
print(f"WORST difference at the band's own tone: {worst_target:.1f} dB")
