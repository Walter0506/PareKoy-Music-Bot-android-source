import sys, wave, numpy as np
w = wave.open(sys.argv[1]); ch = w.getnchannels(); sr = w.getframerate()
a = np.frombuffer(w.readframes(w.getnframes()), dtype=np.int16).astype(float)
a = a.reshape(-1, ch).mean(axis=1)
win = sr // 10
t = np.arange(win) / sr
ref = np.exp(-2j * np.pi * 440 * t)
rows = []
for i in range(0, len(a) - win, win):
    seg = a[i:i + win]
    tone = 2 * abs((seg * ref).sum()) / win          # 440 Hz amplitude
    rms = np.sqrt((seg ** 2).mean())
    rows.append((i / sr, 20 * np.log10(max(tone, 1e-9) / 32768), 20 * np.log10(max(rms, 1e-9) / 32768)))
for r in rows:
    print("%6.1f s  440Hz %7.1f dBFS  all %7.1f dBFS" % r)
