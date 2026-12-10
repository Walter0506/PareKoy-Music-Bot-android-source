"""Static/crackle meter for received TeamTalk audio (tester.wav).
Reports, over the music (frames above -40 dBFS RMS):
 - hf: energy above 12 kHz relative to total (dB)
 - floor: median spectral floor 14-20 kHz (dBFS per bin)
 - clicks: samples whose 2nd difference is > 8x the local median (per second)
 - quiet: RMS in the quietest 50 ms windows (dBFS) - noise between/under music
"""
import sys, wave, numpy as np

def load(p):
    w = wave.open(p)
    ch = w.getnchannels(); n = w.getnframes()
    d = np.frombuffer(w.readframes(n), dtype='<i2').reshape(-1, ch).astype(np.float64) / 32768
    return d.mean(axis=1), w.getframerate()

def measure(x, sr=48000, a=None, b=None):
    if a is not None: x = x[int(a*sr):int(b*sr) if b else None]
    N = 2048
    win = np.hanning(N)
    hf, fl, tot = [], [], 0
    f = np.fft.rfftfreq(N, 1/sr)
    for s in range(0, len(x) - N, N):
        seg = x[s:s+N]
        r = np.sqrt((seg**2).mean())
        if r < 0.01: continue
        P = np.abs(np.fft.rfft(seg*win))**2
        hf.append(P[f > 12000].sum() / P.sum())
        fl.append(np.median(P[(f > 14000) & (f < 20000)]))
    d2 = np.abs(np.diff(x, 2))
    k = 480
    m = len(d2)//k*k
    blk = d2[:m].reshape(-1, k)
    med = np.median(blk, axis=1, keepdims=True) + 1e-6
    clicks = (blk > 8*med).sum() / (len(x)/sr)
    w = 2400
    rms = np.sqrt((x[:len(x)//w*w].reshape(-1, w)**2).mean(axis=1))
    rms = rms[rms > 1e-5]
    q = 20*np.log10(np.percentile(rms, 5)) if len(rms) else -200
    return dict(hf=10*np.log10(np.mean(hf)) if hf else 0, floor=10*np.log10(np.median(fl)/ (N/2)**2) if fl else 0,
                clicks=clicks, quiet=q, music_s=len(hf)*N/sr)

if __name__ == '__main__':
    for p in sys.argv[1:]:
        x, sr = load(p)
        m = measure(x, sr)
        print(f"{p:50s} hf {m['hf']:6.1f} dB  floor14-20k {m['floor']:6.1f} dB  clicks/s {m['clicks']:7.1f}  quiet5% {m['quiet']:6.1f} dB  music {m['music_s']:.0f}s")
