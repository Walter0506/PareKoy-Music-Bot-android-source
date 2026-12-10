#!/usr/bin/env python3
"""0.14 restart test: where in the song is the bot? The test songs are chirps whose pitch says the
position: c1/c3 rise 300 Hz + 20 Hz per second, c2 falls 2500 Hz - 20 Hz per second. This reads the
listener's recording (only the audio that really arrived, so a pause leaves no gap in it), finds the
loudest one or two pitches every half second and prints the song position they stand for. The
biggest jump in position is where the restart was.
usage: chirp.py file.wav [start_s end_s]
"""
import sys, wave
import numpy as np

w = wave.open(sys.argv[1])
sr = w.getframerate(); ch = w.getnchannels()
x = np.frombuffer(w.readframes(w.getnframes()), dtype=np.int16).astype(np.float64)
if ch > 1:
    x = x.reshape(-1, ch).mean(axis=1)
win = sr // 2
lo = float(sys.argv[2]) if len(sys.argv) > 2 else 0
hi = float(sys.argv[3]) if len(sys.argv) > 3 else len(x) / sr
rows = []
for i in range(0, len(x) - win, win):
    t = i / sr
    seg = x[i:i + win] * np.hanning(win)
    spec = np.abs(np.fft.rfft(seg))
    freqs = np.fft.rfftfreq(win, 1 / sr)
    band = (freqs > 200) & (freqs < 4000)
    s = spec * band
    if s.max() < 1e3:
        rows.append((t, None, None)); continue
    k1 = int(s.argmax()); f1 = freqs[k1]
    s2 = s.copy(); s2[max(0, k1 - 40):k1 + 40] = 0
    f2 = freqs[int(s2.argmax())] if s2.max() > 0.2 * s[k1] else None
    rows.append((t, f1, f2))

def pos(f):
    """(rising position, falling position) for one pitch."""
    return (f - 300) / 20, (2500 - f) / 20

for t, f1, f2 in rows:
    if t < lo or t > hi:
        continue
    if f1 is None:
        print(f"{t:7.1f}s  silence"); continue
    a = f"{t:7.1f}s  {f1:7.1f} Hz (rising {pos(f1)[0]:5.1f}s / falling {pos(f1)[1]:5.1f}s)"
    if f2:
        a += f" + {f2:7.1f} Hz (rising {pos(f2)[0]:5.1f}s / falling {pos(f2)[1]:5.1f}s)"
    print(a)
