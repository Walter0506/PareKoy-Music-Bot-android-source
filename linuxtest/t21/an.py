import sys, wave, struct, math, re
def goertzel(x, hz, sr=48000):
    if len(x) < 480: return 0.0
    w = 2*math.pi*hz/sr; c = 2*math.cos(w); q1=q2=0.0; tot=0.0
    for v in x:
        tot += v*v; q0 = c*q1 - q2 + v; q2=q1; q1=q0
    p = q1*q1+q2*q2-q1*q2*c
    return 0 if tot<=0 else (2*p/len(x))/tot
def run(log, wav, freqs, lo, hi):
    w = wave.open(wav); ch = w.getnchannels(); data = w.readframes(w.getnframes())
    s = struct.unpack('<%dh' % (len(data)//2), data)
    mono = s[0::ch]
    pos = 0
    for line in open(log, errors='ignore'):
        m = re.match(r'\s*([\d.]+) LEVEL samples=(\d+) rms=(\S+)', line)
        if not m: continue
        t, n, rms = float(m.group(1)), int(m.group(2)), m.group(3)
        seg = mono[pos:pos+n]; pos += n
        if lo <= t <= hi:
            print("L%6.2f rms %7s " % (t, rms) + " ".join("%dHz=%.2f" % (f, goertzel(seg, f)) for f in freqs))
run(sys.argv[1], sys.argv[2], [int(x) for x in sys.argv[3].split(',')], float(sys.argv[4]), float(sys.argv[5]))
