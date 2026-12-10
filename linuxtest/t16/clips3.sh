#!/bin/bash
# 1.6 continue: 1.5.1 side of the clips (mono channel), then 1.5.1 on the stereo channel, back to mono.
cd /home/sprite/android/P100/linuxtest
export LD_LIBRARY_PATH=/tmp/tt5src/Library/TeamTalkJNI/libs:/tmp/tt5src/Library/TeamTalk_DLL
SC="java --enable-native-access=ALL-UNNAMED -Djava.library.path=/tmp/tt5src/Library/TeamTalkJNI/libs -cp /tmp/cb160v:../app/libs/TeamTalk5.jar SetCodec 127.0.0.1 10335"
$SC 1 >> t16/codec_mono.log 2>&1
for e in flat bass atmos; do
  rm -rf t16/c2_151_$e
  cp t16/eq_$e.json /tmp/eq16c_151_$e.json
  FQ=1 S=t16/q.txt D=60 O=t16/c2_151_$e CB=/tmp/cb151v X="-Deq=/tmp/eq16c_151_$e.json" bash run100.sh >/dev/null 2>&1
done
$SC 2 >> t16/codec_stereo.log 2>&1
for e in flat atmos; do
  rm -rf t16/st_151_$e
  cp t16/eq_$e.json /tmp/eq16s_151_$e.json
  FQ=1 S=t16/q.txt D=60 O=t16/st_151_$e CB=/tmp/cb151v X="-Deq=/tmp/eq16s_151_$e.json" bash run100.sh >/dev/null 2>&1
done
$SC 1 >> t16/codec_mono.log 2>&1
echo done > t16/clips3.done
