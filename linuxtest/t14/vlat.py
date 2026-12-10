import sys,re
# delay from "SENT CH: v N" to the first block whose level is within 25% (in dB terms: 2.5 dB) of the new steady level
lines=open(sys.argv[1]).read().splitlines()
lv=[];sent=[]
for l in lines:
    m=re.match(r'\s*([\d.]+) LVL (\d+)',l)
    if m: lv.append((float(m.group(1)),int(m.group(2))))
    m=re.match(r'\s*([\d.]+) SENT CH: v (\d+)',l)
    if m: sent.append((float(m.group(1)),int(m.group(2))))
import math
res=[]
for k,(t,v) in enumerate(sent):
    end=sent[k+1][0] if k+1<len(sent) else lv[-1][0]
    before=[x for tt,x in lv if t-1.5<tt<t]
    after=[x for tt,x in lv if end-1.5<tt<end]
    if not before or not after: continue
    b=sorted(before)[len(before)//2]; a=sorted(after)[len(after)//2]
    # first block past half way (in dB) from old to new level
    db=lambda x:20*math.log10(max(x,1))
    mid=(db(b)+db(a))/2
    first=None
    for tt,x in lv:
        if tt<t: continue
        if (a<b and db(x)<mid) or (a>b and db(x)>mid): first=tt;break
    res.append(first-t)
    print("v %3d at %.2f: level %d -> %d, heard after %.0f ms"%(v,t,b,a,(first-t)*1000))
res.sort(); print("median %.0f ms"%(1000*res[len(res)//2]))
