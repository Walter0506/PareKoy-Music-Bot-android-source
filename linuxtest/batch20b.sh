#!/bin/bash
cd /home/sprite/android/Parekoy016/linuxtest
export CB=/tmp/cb16
echo "resume $(date)"
./run12.sh xf1 results10/xf1.txt 130 "-Dadmins=tester"; python3 xfcheck12.py xf1 > /tmp/t12/xf1.check.txt 2>&1; echo "done xf1"
./run12.sh xf1eq results10/xf1.txt 130 "-Dadmins=tester -Deq=$PWD/xfeq12.json"; python3 xfcheck12.py xf1eq > /tmp/t12/xf1eq.check.txt 2>&1; echo "done xf1eq"
for s in run19jail run16move run16pause run17ytm run18a run18b run18c run19ap; do
  echo "== $s $(date +%T)"; ./$s.sh; while pgrep -f "LinuxRun" >/dev/null; do sleep 2; done
done
echo "BATCH20ALL DONE $(date)"
