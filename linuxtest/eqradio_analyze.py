#!/usr/bin/env python3
"""0.12: a live SomaFM station through the bot; the 1kHz band goes to -24 dB at 20-35 s and 50-65 s.
Prints the 1kHz third-octave level against the average of 500Hz and 2kHz, every 3 s."""
import sys, wave, numpy as np
w = wave.open(sys.argv[1]); r = w.getframerate()
x = np.frombuffer(w.readframes(w.getnframes()), dtype=np.int16).astype(float)
print('recorded audio', round(len(x) / r, 1), 's')
def band(seg, fc):
    win = np.hanning(len(seg)); sp = np.abs(np.fft.rfft(seg * win)) ** 2; f = np.fft.rfftfreq(len(seg), 1 / r)
    sel = (f > fc / 2 ** (1 / 6)) & (f < fc * 2 ** (1 / 6)); return 10 * np.log10(sp[sel].sum() + 1e-9)
for t in range(4, int(len(x) / r) - 2, 3):
    seg = x[int(t * r):int((t + 3) * r)]
    print(f"{t:3d}-{t + 3}s: 1kHz minus avg(500Hz,2kHz) = {band(seg, 1000) - (band(seg, 500) + band(seg, 2000)) / 2:+6.1f} dB")
