#!/bin/bash
# Builds the libvidstab stand-in for each ABI into app/src/main/jniLibs/<abi>/libparekoy_vidstab.so
# Needs clang and ld.lld (no NDK: the library uses no libc).
set -e
cd "$(dirname "$0")"
OUT=../../app/src/main/jniLibs
for pair in arm64-v8a:aarch64-linux-android21 armeabi-v7a:armv7a-linux-androideabi21; do
  abi=${pair%%:*}; tgt=${pair#*:}
  mkdir -p "$OUT/$abi"
  clang --target=$tgt -O2 -fPIC -ffreestanding -fno-stack-protector -fvisibility=hidden -nostdlib -shared \
    -fuse-ld=lld -Wl,-soname,libvidstab.so -Wl,--hash-style=both -Wl,-z,max-page-size=16384 \
    -Wl,-z,noexecstack -Wl,--no-undefined -Wl,--build-id=sha1 \
    -o "$OUT/$abi/libparekoy_vidstab.so" vidstab_stub.c
  echo "$abi: $(wc -c < "$OUT/$abi/libparekoy_vidstab.so") bytes"
done
# check: the stand-in must define every vid.stab name libavfilter imports (BIND_NOW: one missing name
# and ffmpeg won't start at all). Pass the youtubedl-android ffmpeg package's libavfilter to check it.
if [ -n "$1" ]; then
  missing=$(LC_ALL=C comm -23 <(llvm-nm -D --undefined-only "$1" | awk '{print $2}' | sed 's/@.*//' | LC_ALL=C sort -u | grep -E '^(vs|VS_|getInterpolation)' | grep -vx vsnprintf) \
                         <(llvm-nm -D --defined-only "$OUT/arm64-v8a/libparekoy_vidstab.so" | awk '{print $3}' | LC_ALL=C sort -u))
  [ -z "$missing" ] && echo "all vid.stab names defined" || { echo "MISSING: $missing"; exit 1; }
fi
