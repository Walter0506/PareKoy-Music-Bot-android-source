cd /home/sprite/android/P100/linuxtest
CB=${CB:-/tmp/cbfinal}; T=${T:-final}
while pgrep -f "Listener 127" >/dev/null; do sleep 2; done
FQ=1 S=t15/xf.txt D=172 O=t151/xf_$T CB=$CB bash run100.sh >/dev/null 2>&1
FQ=1 S=t151/stall.txt D=48 O=t151/stall_$T CB=$CB bash run100.sh >/dev/null 2>&1
FQ=1 S=t15/s5.txt D=55 O=t151/s5_$T CB=$CB bash run100.sh >/dev/null 2>&1
FQ=1 S=t15/p3a.txt D=48 O=t151/p3a_$T CB=$CB bash run100.sh >/dev/null 2>&1
FQ=1 S=t151/slowxf.txt D=60 O=t151/slow_$T CB=$CB bash run100.sh >/dev/null 2>&1
FQ=1 S=t151/auto.txt D=44 O=t151/auto_$T CB=$CB bash run100.sh >/dev/null 2>&1
FQ=1 S=t15/p2.txt D=82 O=t151/p2_$T CB=$CB bash run100.sh >/dev/null 2>&1
FQ=1 S=t15/p3.txt D=205 O=t151/p3_$T CB=$CB bash run100.sh >/dev/null 2>&1
FQ=1 S=t15/wd.txt D=160 O=t151/wd_$T CB=$CB bash run100.sh >/dev/null 2>&1
FQ=1 S=t151/yt0.txt D=95 O=t151/yt0_$T CB=$CB bash run100.sh >/dev/null 2>&1
FQ=1 S=t15/yt.txt D=176 O=t151/yt_$T CB=$CB bash run100.sh >/dev/null 2>&1
echo done > t151/final_$T.done
