cd /home/sprite/android/P100/linuxtest
while pgrep -f "Listener 127" >/dev/null; do sleep 2; done
for v in 160 151; do for e in flat bass atmos; do
  cp t16/eq_$e.json /tmp/eq16_$v_$e.json
  FQ=1 S=t16/q.txt D=60 O=t16/q_${v}_$e CB=/tmp/cb$v X="-Deq=/tmp/eq16_$v_$e.json" bash run100.sh >/dev/null 2>&1
done; done
cp t16/eq_atmos.json /tmp/eq16_chk.json
FQ=1 S=t151/check151.txt D=70 O=t16/check_160 CB=/tmp/cb160 X="-Deq=/tmp/eq16_chk.json" bash run100.sh >/dev/null 2>&1
FQ=1 S=t151/stall.txt D=48 O=t16/stall_160 CB=/tmp/cb160 X="-Deq=/tmp/eq16_chk.json" bash run100.sh >/dev/null 2>&1
echo done > t16/all.done
