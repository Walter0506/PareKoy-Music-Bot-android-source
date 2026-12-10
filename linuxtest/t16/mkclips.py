import subprocess, numpy as np, wave, os, sys
T = '/home/sprite/android/P100/linuxtest/t16'
OUT = '/home/sprite/parekoy-1.6-clips'
os.makedirs(OUT, exist_ok=True)

def load(p):
    w = wave.open(p)
    ch = w.getnchannels(); n = w.getnframes()
    d = np.frombuffer(w.readframes(n), dtype='<i2').reshape(-1, ch).astype(np.float64) / 32768
    return d, ch

def split(d):
    # received audio only: gento then acoustic. Find the quietest 200 ms between 20 s and 30 s.
    m = d.mean(axis=1)
    b = 9600
    best, at = 9, 25 * 48000
    for s in range(20 * 48000, min(31 * 48000, len(m) - b), 2400):
        r = np.sqrt((m[s:s + b] ** 2).mean())
        if r < best: best, at = r, s
    return at

def enc(d, ch, a, b, name):
    seg = (np.clip(d[a:b], -1, 1) * 32767).astype('<i2')
    tmp = '/tmp/clip_tmp.wav'
    w = wave.open(tmp, 'wb'); w.setnchannels(ch); w.setsampwidth(2); w.setframerate(48000); w.writeframes(seg.tobytes()); w.close()
    subprocess.run(['ffmpeg', '-v', 'error', '-y', '-i', tmp, '-c:a', 'libmp3lame', '-b:a', '256k', f'{OUT}/{name}.mp3'], check=True)

for v, vn in (('151', '1.5.1'), ('160', '1.6')):
    for e, en in (('flat', 'Flat'), ('bass', 'BassBoost'), ('atmos', 'DolbyAtmos')):
        d, ch = load(f'{T}/c2_{v}_{e}/tester.wav')
        s = split(d)
        if e != 'atmos' or True:
            enc(d, ch, 0, s, f'Gento-{en}-{vn}')
        if e == 'atmos':
            enc(d, ch, s, len(d), f'Acoustic-{en}-{vn}')
        print(v, e, 'split at', round(s / 48000, 2), 'len', round(len(d) / 48000, 2))
    for e, en in (('flat', 'Flat'), ('atmos', 'DolbyAtmos')):
        d, ch = load(f'{T}/st_{v}_{e}/tester.wav')
        s = split(d)
        enc(d, ch, 0, s, f'Stereo-Gento-{en}-{vn}')
        L, R = d[s:, 0], d[s:, 1]
        for nm, a, b in (('gento', 0, s), ('acoustic', s, len(d))):
            L, R = d[a:b, 0], d[a:b, 1]
            mono = (L + R) / 2
            corr = np.corrcoef(L, R)[0, 1]
            drop = 10 * np.log10((mono ** 2).mean() / (((L ** 2).mean() + (R ** 2).mean()) / 2))
            side = 10 * np.log10(((L - R) / 2) ** 2 .mean() / (mono ** 2).mean()) if False else 10 * np.log10((((L - R) / 2) ** 2).mean() / (mono ** 2).mean())
            print('STEREO', v, e, nm, 'ch', ch, 'corr', round(corr, 3), 'mono_drop_dB', round(drop, 2), 'side_vs_mid_dB', round(side, 1))
