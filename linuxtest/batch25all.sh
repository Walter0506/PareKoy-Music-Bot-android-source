#!/bin/bash
# 0.25: the 0.15-0.22 checks again (command test, crossfade, filter, YouTube Live, jail, 0.16-0.18
# commands, autoplay). The 0.20 results are kept in /tmp/v024snap to compare against.
cd /home/sprite/android/Parekoy016/linuxtest
export CB=/tmp/cb16
rm -rf /tmp/v024snap; mkdir -p /tmp/v024snap
for d in /tmp/t19g /tmp/t12 /tmp/t15ap /tmp/t15jail /tmp/t16mv /tmp/t18b /tmp/t16p /tmp/t17 /tmp/t18; do [ -d $d ] && cp -r $d /tmp/v024snap/; done
echo "start $(date)"
./batch20.sh
echo "== filter $(date +%T)"
sed 's#t20/filter#t23/filter#; s#/tmp/t20f#/tmp/t23f#g' run20filter.sh > /tmp/run23filter.sh; chmod +x /tmp/run23filter.sh; /tmp/run23filter.sh
echo "== live $(date +%T)"
./run19gr.sh live25 t22/live.txt 86 "-Dadmins=tester"
for s in run19jail run16move run16pause run17ytm run18a run18b run18c run19ap; do
  echo "== $s $(date +%T)"; ./$s.sh; while pgrep -f "LinuxRun" >/dev/null; do sleep 2; done
done
echo "BATCH25ALL DONE $(date)"
echo "== empty channel $(date +%T)"; ./run24ap.sh
echo "== clock $(date +%T)"; ./run24clock.sh
echo "ALL25 DONE $(date)"
== qq $(date +%T) ; ./run24qq.sh; echo "QQ DONE $(date)"
