#!/bin/bash
# 0.25 rerun: the first batch25all run used 0.24 classes (cb16 was rebuilt for 0.25 at 04:45).
# Same checks, 0.25 classes in /tmp/cb16, compared with the 0.24 snapshot in /tmp/v024snap (NOT retaken).
cd /home/sprite/android/Parekoy016/linuxtest
export CB=/tmp/cb16
strings /tmp/cb16/com/parekoy/bot/ParekoyBot.class | grep -x "0.25" || { echo "cb16 is not 0.25"; exit 1; }
echo "start $(date)"
./batch20.sh
echo "== filter $(date +%T)"
sed 's#t20/filter#t23/filter#; s#/tmp/t20f#/tmp/t23f#g' run20filter.sh > /tmp/run23filter.sh; chmod +x /tmp/run23filter.sh; /tmp/run23filter.sh
echo "== live $(date +%T)"
./run19gr.sh live25 t22/live.txt 86 "-Dadmins=tester"
for s in run19jail run16move run16pause run17ytm run18a run18b run18c run19ap; do
  echo "== $s $(date +%T)"; ./$s.sh; while pgrep -f "LinuxRun" >/dev/null; do sleep 2; done
done
echo "BATCH25R DONE $(date)"
echo "== empty channel $(date +%T)"
sed 's#O=t24/ap#O=t25/ap#' run24ap.sh > /tmp/run25ap.sh; chmod +x /tmp/run25ap.sh; /tmp/run25ap.sh
echo "== clock $(date +%T)"
O=t25/clock ./run24clock.sh
echo "ALL25R DONE $(date)"
