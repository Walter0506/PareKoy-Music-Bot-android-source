#!/bin/bash
cd /home/sprite/android/Parekoy016/linuxtest
export CB=/tmp/cb16
echo "start $(date)"
./batch20.sh
for s in run19jail run16move run16pause run17ytm run18a run18b run18c run19ap; do
  echo "== $s $(date +%T)"; ./$s.sh; while pgrep -f "LinuxRun" >/dev/null; do sleep 2; done
done
echo "BATCH20ALL DONE $(date)"
