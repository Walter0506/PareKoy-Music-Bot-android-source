cd /home/sprite/android/P100/linuxtest
FQ=1 S=t15/p2.txt D=82 O=t15/f_p2_14 CB=/tmp/cb14 bash run100.sh
FQ=1 S=t15/p2.txt D=82 O=t15/f_p2_15 bash run100.sh
FQ=1 S=t15/yt.txt D=176 O=t15/f_yt_14 CB=/tmp/cb14 bash run100.sh
FQ=1 S=t15/yt.txt D=176 O=t15/f_yt_15 bash run100.sh
FQ=1 S=t15/p3.txt D=205 O=t15/f_p3_15 bash run100.sh
FQ=1 S=t15/wd.txt D=160 O=t15/f_wd_15 bash run100.sh
echo ALLDONE > t15/final.done
