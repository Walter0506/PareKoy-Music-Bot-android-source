# one.sh SCRIPT DURATION OUTDIR CB [debug]
cd /home/sprite/android/P100/linuxtest
while pgrep -f "Listener 127" >/dev/null; do sleep 2; done
X=""; [ -n "$5" ] && X="-Dparekoy.debugblend=true"
FQ=1 S=$1 D=$2 O=$3 CB=$4 X="$X" bash run100.sh >/dev/null 2>&1
