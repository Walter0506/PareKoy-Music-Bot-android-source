cd /home/sprite/android/P100/linuxtest
CB=${CB:-/tmp/cbfix}; T=${T:-fix}
FQ=1 S=t151/auto.txt D=44 O=t151/auto_$T CB=$CB bash run100.sh >/dev/null 2>&1
FQ=1 S=t151/yt0.txt D=95 O=t151/yt0_$T CB=$CB bash run100.sh >/dev/null 2>&1
FQ=1 S=t15/yt.txt D=176 O=t151/yt_$T CB=$CB bash run100.sh >/dev/null 2>&1
FQ=1 S=t15/p2.txt D=82 O=t151/p2_$T CB=$CB bash run100.sh >/dev/null 2>&1
FQ=1 S=t15/p3.txt D=205 O=t151/p3_$T CB=$CB bash run100.sh >/dev/null 2>&1
FQ=1 S=t15/wd.txt D=160 O=t151/wd_$T CB=$CB bash run100.sh >/dev/null 2>&1
echo done > t151/suite_$T.done
