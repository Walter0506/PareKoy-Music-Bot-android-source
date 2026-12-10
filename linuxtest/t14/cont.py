import wave,numpy as np,sys
w=wave.open(sys.argv[1]); sr=w.getframerate(); ch=w.getnchannels()
x=np.frombuffer(w.readframes(w.getnframes()),dtype=np.int16).reshape(-1,ch)[:,0].astype(float)
N=int(sr*0.005)
nz=np.nonzero(np.abs(x)>50)[0]; st=nz[0]
out=[]
for k in range(st, len(x)-N, N):
    r=np.sqrt((x[k:k+N]**2).mean())
    out.append(r)
out=np.array(out)
# windows much quieter than neighbours (gap)
for i in range(4,len(out)-4):
    nb=np.median(np.r_[out[i-4:i-1],out[i+2:i+5]])
    if nb>100 and out[i]<nb*0.3: print("dip at %.3f s: %d vs %d"%((st+i*N)/sr,out[i],nb))
print("len %.2f s"%(len(x)/sr))
