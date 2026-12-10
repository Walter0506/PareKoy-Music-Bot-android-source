"""1.5.1 blend check from what the listener received (tester.wav + tester.log).
For each 'p <url .../fNNN.mp3>' command: Goertzel level of the old and the new tone per 20 ms.
  silence  = ms where old+new combined level < 10% of the steady level (plus time the stream ran dry)
  blend    = ms where both tones are above 5% of their steady level (the crossfade as heard)
  heard_at = ms from the command to the new tone reaching 5%
Usage: blend.py dir [names-of-freqs-in-order]"""
import sys, re, wave, struct, math
d = sys.argv[1]
log = open(d + '/tester.log', errors='replace').read().splitlines()
w = wave.open(d + '/tester.wav'); SR = w.getframerate(); ch = w.getnchannels()
raw = w.readframes(w.getnframes())
n = len(raw) // (2 * ch)
x = struct.unpack('<%dh' % (n * ch), raw[:n * ch * 2])
if ch == 2: x = [(x[2*i] + x[2*i+1]) / 2 for i in range(n)]
blocks = []; cmds = []; t00 = None
for ln in log:
    m = re.match(r'\s*([\d.]+) B (\d+) (\d+) (\d+) (\d+)', ln)
    if m:
        rel, ab = float(m.group(1)), int(m.group(2))
        if t00 is None: t00 = ab - rel * 1000
        blocks.append((ab, int(m.group(3)))); continue
    m = re.match(r'\s*([\d.]+) SENT CH: (.*)', ln)
    if m: cmds.append((None, float(m.group(1)), m.group(2)))
cmds = [(t00 + r * 1000, r, c) for _, r, c in cmds]
# sample index at arrival time, and dry time: arrival clock ahead of audio
idx = []; s = 0; t0 = blocks[0][0]
dry = []  # (sample index, extra dry ms before this block)
mx = 0
for ab, fr in blocks:
    lag = (ab - t0) - s * 1000.0 / SR
    if lag > mx + 25: dry.append((s, lag - mx))
    mx = max(mx, lag)
    idx.append((ab, s)); s += fr
def sample_at(ms):
    best = 0
    for ab, si in idx:
        if ab <= ms: best = si
        else: break
    return best
def goertzel(a, b, f):
    k = 2 * math.cos(2 * math.pi * f / SR); s1 = s2 = 0.0
    L = b - a
    for i in range(a, b):
        s0 = x[i] * HANN[i - a] + k * s1 - s2; s2 = s1; s1 = s0
    p = s1 * s1 + s2 * s2 - k * s1 * s2
    return math.sqrt(max(p, 0)) * 4 / (b - a)
W = SR // 50
HANN = [0.5 - 0.5 * math.cos(2 * math.pi * i / (W - 1)) for i in range(W)]
DBG = float(sys.argv[2]) if len(sys.argv)>2 else 0
xfv = 0.0; prevf = None
rows = []
for i, (ab, rel, c) in enumerate(cmds):
    m = re.match(r'xf (\d+(?:\.\d+)?)', c)
    if m: xfv = float(m.group(1)); continue
    m = re.search(r'/f(\d+)\.mp3', c)
    if not m or ab is None: continue
    nf = int(m.group(1))
    nxt = next((a for a, r2, c2 in cmds[i+1:] if re.match(r'(p|u|q|pn|n|b|s|nn|bb|rf|xf|ss|x) ', c2 + ' ') and not c2.startswith('xf')), None)
    blend = max(0.3, xfv)
    end_ms = min(ab + (blend + 6) * 1000, nxt if nxt else 1e18)
    a = sample_at(ab); b = sample_at(end_ms) if end_ms < blocks[-1][0] else n
    if prevf is None:
        prevf = nf; continue
    of = prevf; prevf = nf
    lv = []
    for j in range(a, b - W, W):
        lv.append((goertzel(j, j + W, of), goertzel(j, j + W, nf)))
    if not lv: continue
    ref_o = max(l[0] for l in lv[:5]) or 1
    ref_n = max(l[1] for l in lv[-10:]) or 1
    sil = 0; dip = 0; both = 0; heard = None; gone = None
    for k, (lo, ln_) in enumerate(lv):
        ro, rn = lo / ref_o, ln_ / ref_n
        if math.hypot(ro, rn) < 0.10: sil += 20
        if ro > 0.1 and rn > 0.1: both += 20
        if heard is None and rn > 0.1: heard = k * 20
        if math.hypot(ro, rn) < 0.6: dip += 20
    drym = sum(dm for si, dm in dry if a <= si < b)
    if DBG and abs(rel-DBG)<0.5:
        for k,(lo,ln_) in enumerate(lv): print('  %5d %6.3f %6.3f'%(k*20, lo/ref_o, ln_/ref_n))
    rows.append((rel, xfv, of, nf, sil, drym, dip, both, heard))
    print('t=%6.1f xf %-4g f%-4d -> f%-4d | silence %4d ms (+ran dry %3d ms) | dips %3d ms | both heard %5d ms | new heard %s ms after' % (rel, xfv, of, nf, sil, drym, dip, both, heard))
