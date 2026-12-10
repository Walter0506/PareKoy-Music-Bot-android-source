import re,sys,statistics
def run(d):
    T=[l for l in open(d+'/tester.log',errors='replace') if re.match(r'\s*\d',l)]
    rows=[];cur=None
    for l in T:
        t=float(l.split()[0]); m=l[8:].strip()
        if m.startswith('SENT') and ': p ' in m: cur={'q':m.split(': p ',1)[1],'t':t}; rows.append(cur)
        elif cur and m.startswith('REPLY') and 'Now Playing' in m and 'np' not in cur: cur['np']=t-cur['t']
        elif cur and m.startswith('AUDIO ON') and 'a' not in cur: cur['a']=t-cur['t']
    B=open(d+'/bot.log',errors='replace').read()
    lk=re.findall(r'Lookup took (\d+) ms',B); asked=re.findall(r'Now playing: .*?, (\d+) ms after it was asked for',B)
    for i,r in enumerate(rows):
        print("%-45s np=%5s audio=%5s lookup=%s started=%s"%(r['q'][:45],'%.2f'%r['np'] if 'np' in r else '-','%.2f'%r['a'] if 'a' in r else '-',lk[i] if i<len(lk) else '-',asked[i] if i<len(asked) else '-'))
    a=[r['a'] for r in rows if 'a' in r]; n=[r['np'] for r in rows if 'np' in r]
    print("MEDIAN audio %.2f s (n=%d)  np %.2f s (n=%d)  mean audio %.2f"%(statistics.median(a),len(a),statistics.median(n),len(n),statistics.mean(a)))
for d in sys.argv[1:]: print('==',d); run(d)
