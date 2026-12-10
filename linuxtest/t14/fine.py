import sys,wave,numpy as np
w=wave.open(sys.argv[1]);sr=w.getframerate();ch=w.getnchannels()
x=np.frombuffer(w.readframes(w.getnframes()),dtype=np.int16).astype(float)
if ch>1:x=x.reshape(-1,ch).mean(axis=1)
lo,hi=float(sys.argv[2]),float(sys.argv[3]);fmin,fmax=float(sys.argv[4]),float(sys.argv[5]);mode=sys.argv[6]
win=sr//4;N=sr*2
for t in np.arange(lo,hi,0.25):
    i=int(t*sr);seg=x[i:i+win]*np.hanning(win)
    sp=np.abs(np.fft.rfft(seg,N));fr=np.fft.rfftfreq(N,1/sr)
    m=(fr>fmin)&(fr<fmax);k=np.argmax(sp*m)
    a,b,c=np.log(sp[k-1:k+2]+1e-9);d=0.5*(a-c)/(a-2*b+c);f=fr[k]+d*(fr[1]-fr[0])
    f-= 0 # center of window
    tc=t+win/sr/2
    p=(f-300)/20 if mode=='r' else (2500-f)/20
    print(f"{tc:7.2f} {f:8.1f} pos {p:6.2f} offset {p-tc:6.3f}")
