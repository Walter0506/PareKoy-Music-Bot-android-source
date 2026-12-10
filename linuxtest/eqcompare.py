#!/usr/bin/env python3
"""0.12: compare Parekoy's Java equalizer with ffmpeg running the exact filter string Python 3.3 builds.

For each setting: make the settings JSON (Python's global_settings keys), ask the Java code for Python's
filter string, run a stereo noise file through ffmpeg with it and through the Java code, then compare:
- the band levels (output over input, in dB, at the 10 band frequencies and a few between them),
- the difference between the two outputs, relative to the output (dB; lower is closer).
"""
import json, os, subprocess, sys
import numpy as np

W = "/tmp/eq12"
os.makedirs(W, exist_ok=True)
CP = sys.argv[1] if len(sys.argv) > 1 else "/tmp/cb12"
RATE = 48000
FREQS = [31.25, 62.5, 125, 250, 500, 1000, 2000, 4000, 8000, 16000]
PROBE = FREQS + [45, 90, 180, 350, 700, 1400, 2800, 5600, 11000]

rng = np.random.default_rng(12)
N = RATE * 12
# two different noises (left and right are partly the same, like music), about -20 dBFS RMS
c = rng.standard_normal(N)
x = np.stack([c * 0.7 + rng.standard_normal(N) * 0.3, c * 0.7 + rng.standard_normal(N) * 0.3], axis=1)
x *= 0.1 / np.sqrt(np.mean(x ** 2))
x = x.astype(np.float32)
x.tofile(f"{W}/in.f32")


def spectrum(sig):
    """Welch power spectrum of the mid (L+R)/2, 16384-point Hann windows."""
    m = sig.mean(axis=1)
    n = 16384
    win = np.hanning(n)
    acc = np.zeros(n // 2 + 1)
    k = 0
    for i in range(RATE, len(m) - n, n // 2):
        acc += np.abs(np.fft.rfft(m[i:i + n] * win)) ** 2
        k += 1
    return acc / k


SX = spectrum(x)
freqs_fft = np.fft.rfftfreq(16384, 1 / RATE)


def band_db(sy, f):
    # average over a third of an octave around f, so noise does not wobble the number
    lo, hi = f / 2 ** (1 / 6), f * 2 ** (1 / 6)
    sel = (freqs_fft >= lo) & (freqs_fft <= hi)
    return 10 * np.log10(sy[sel].sum() / SX[sel].sum())


def run(name, settings):
    sj = f"{W}/{name}.json"
    json.dump(settings, open(sj, "w"))
    filt = subprocess.run(["java", "-cp", CP, "EqCompare", "filter", sj], capture_output=True, text=True).stdout.strip()
    subprocess.run(["ffmpeg", "-hide_banner", "-loglevel", "error", "-y", "-f", "f32le", "-ar", "48000", "-ac", "2",
                    "-i", f"{W}/in.f32", "-af", filt, "-f", "f32le", "-ar", "48000", "-ac", "2", f"{W}/{name}.ff.f32"],
                   check=True)
    jr = subprocess.run(["java", "-cp", CP, "EqCompare", "run", sj, f"{W}/in.f32", f"{W}/{name}.java.f32"],
                        capture_output=True, text=True)
    ff = np.fromfile(f"{W}/{name}.ff.f32", dtype=np.float32).reshape(-1, 2)
    jv = np.fromfile(f"{W}/{name}.java.f32", dtype=np.float32).reshape(-1, 2)
    n = min(len(ff), len(jv))
    ff, jv = ff[:n], jv[:n]
    seg = slice(RATE, n - RATE)
    diff = 10 * np.log10(np.mean((ff[seg] - jv[seg]) ** 2) / np.mean(ff[seg] ** 2) + 1e-30)
    sf, sj_ = spectrum(ff), spectrum(jv)
    bf = [band_db(sf, f) for f in PROBE]
    bj = [band_db(sj_, f) for f in PROBE]
    worst = max(abs(a - b) for a, b in zip(bf, bj))
    # stereo: correlation of left and right (1 = mono), to show width changes
    corr_ff = np.corrcoef(ff[seg, 0], ff[seg, 1])[0, 1]
    corr_jv = np.corrcoef(jv[seg, 0], jv[seg, 1])[0, 1]
    return filt, bf, bj, worst, diff, corr_ff, corr_jv, jr.stderr.strip()


def custom(levels, amount=0, width=50):
    return {"global_eq": levels, "eq_preset": "Custom", "dolby_atmos_enabled": False,
            "custom_reverb_amount": amount, "custom_reverb_width": width}


cases = []
for i in range(10):
    lv = [0.0] * 10; lv[i] = 12.0
    cases.append((f"band{i}+12", custom(lv)))
    lv = [0.0] * 10; lv[i] = -24.0
    cases.append((f"band{i}-24", custom(lv)))
for p in ["Flat", "Small Room", "Big Room", "Concert Hall", "Home Theater", "Outdoor", "TV", "In-Car", "Studio",
          "Cinema", "Bass Boost", "Treble Boost", "Vocal", "Electronic", "Rock"]:
    cases.append(("preset " + p, {"global_eq": [0.0] * 10, "eq_preset": p}))
cases.append(("custom room 60/80", custom([3.0, 2, 0, 0, -2, 0, 1, 2, 0, 0], 60, 80)))
cases.append(("custom room 30/0", custom([0.0] * 10, 30, 0)))
cases.append(("atmos 50/50/50", {"global_eq": [0.0] * 10, "eq_preset": "Custom", "dolby_atmos_enabled": True}))
cases.append(("atmos 100/100/100", {"global_eq": [0.0] * 10, "eq_preset": "Custom", "dolby_atmos_enabled": True,
                                     "dolby_atmos_level": 100, "dolby_atmos_spatial": 100, "dolby_atmos_reverb": 100}))
cases.append(("atmos 20/0/0", {"global_eq": [0.0] * 10, "eq_preset": "Custom", "dolby_atmos_enabled": True,
                                "dolby_atmos_level": 20, "dolby_atmos_spatial": 0, "dolby_atmos_reverb": 0}))
cases.append(("Rock + atmos + Concert Hall-like", {"global_eq": [0.0] * 10, "eq_preset": "Concert Hall",
                                                  "dolby_atmos_enabled": True, "dolby_atmos_level": 70,
                                                  "dolby_atmos_spatial": 40, "dolby_atmos_reverb": 80}))
cases.append(("all bands +12 (limiter works hard)", custom([12.0] * 10)))

worst_all = 0
ONLY = os.environ.get("ONLY")
for name, st in cases:
    if ONLY and ONLY not in name:
        continue
    tag = name.replace(" ", "_").replace("/", "-").replace("+", "p")
    filt, bf, bj, worst, diff, cff, cjv, perf = run(tag, st)
    worst_all = max(worst_all, worst)
    print(f"== {name}")
    print(f"   python filter: {filt}")
    print("   band dB (ffmpeg): " + " ".join(f"{v:+6.2f}" for v in bf[:10]))
    print("   band dB (java)  : " + " ".join(f"{v:+6.2f}" for v in bj[:10]))
    print(f"   largest band difference (19 points): {worst:.2f} dB; java minus ffmpeg: {diff:.1f} dB below the output;"
          f" L/R correlation ffmpeg {cff:.3f} java {cjv:.3f}; {perf}")
print(f"WORST band difference over all cases: {worst_all:.2f} dB")
