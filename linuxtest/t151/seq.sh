cd /home/sprite/android/P100/linuxtest
CB=${CB:-/tmp/cbfix}; T=${T:-fix}
FQ=1 S=t15/xf.txt D=172 O=t151/xf_$T CB=$CB bash run100.sh >/dev/null 2>&1
FQ=1 S=t15/s5.txt D=55 O=t151/s5_$T CB=$CB bash run100.sh >/dev/null 2>&1
FQ=1 S=t15/p3a.txt D=48 O=t151/p3a_$T CB=$CB bash run100.sh >/dev/null 2>&1
FQ=1 S=t151/slowxf.txt D=60 O=t151/slow_$T CB=$CB bash run100.sh >/dev/null 2>&1
echo done > t151/seq_$T.done
