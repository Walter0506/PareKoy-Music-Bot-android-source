#!/bin/bash
# 1.6 continue: re-record the before/after clips on the mono channel, then Flat/Atmos on a stereo channel.
cd /home/sprite/android/P100/linuxtest
export LD_LIBRARY_PATH=/tmp/tt5src/Library/TeamTalkJNI/libs:/tmp/tt5src/Library/TeamTalk_DLL
SC="java --enable-native-access=ALL-UNNAMED -Djava.library.path=/tmp/tt5src/Library/TeamTalkJNI/libs -cp /tmp/cb160v:../app/libs/TeamTalk5.jar SetCodec 127.0.0.1 10335"
$SC 1 > t16/codec_mono.log 2>&1
for v in 160 151; do for e in flat bass atmos; do
  cp t16/eq_$e.json /tmp/eq16c_${v}_$e.json
  FQ=1 S=t16/q.txt D=60 O=t16/c2_${v}_$e CB=/tmp/cb${v}v X="-Deq=/tmp/eq16c_${v}_$e.json" bash run100.sh >/dev/null 2>&1
done; done
$SC 2 > t16/codec_stereo.log 2>&1
for v in 160 151; do for e in flat atmos; do
  cp t16/eq_$e.json /tmp/eq16s_${v}_$e.json
  FQ=1 S=t16/q.txt D=60 O=t16/st_${v}_$e CB=/tmp/cb${v}v X="-Deq=/tmp/eq16s_${v}_$e.json" bash run100.sh >/dev/null 2>&1
done; done
$SC 1 >> t16/codec_mono.log 2>&1
echo done > t16/clips2.done
