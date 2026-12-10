#!/bin/bash
# 0.22: the 0.15-0.21 checks again (command test, crossfade, filter, YouTube Live, jail, 0.16-0.18
# commands, autoplay). The 0.20 results are kept in /tmp/v021snap to compare against.
cd /home/sprite/android/Parekoy016/linuxtest
export CB=/tmp/cb16
rm -rf /tmp/v021snap; mkdir -p /tmp/v021snap
for d in /tmp/t19g /tmp/t12 /tmp/t15ap /tmp/t15jail /tmp/t16mv /tmp/t18b /tmp/t16p /tmp/t17 /tmp/t18; do [ -d $d ] && cp -r $d /tmp/v021snap/; done
echo "start $(date)"
./batch20.sh
echo "== filter $(date +%T)"
sed 's#t20/filter#t22/filter#; s#/tmp/t20f#/tmp/t22f#g' run20filter.sh > /tmp/run22filter.sh; chmod +x /tmp/run22filter.sh; /tmp/run22filter.sh
echo "== live $(date +%T)"
./run19gr.sh live22 t22/live.txt 86 "-Dadmins=tester"
for s in run19jail run16move run16pause run17ytm run18a run18b run18c run19ap; do
  echo "== $s $(date +%T)"; ./$s.sh; while pgrep -f "LinuxRun" >/dev/null; do sleep 2; done
done
echo "BATCH22ALL DONE $(date)"
