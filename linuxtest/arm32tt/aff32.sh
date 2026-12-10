#!/bin/bash
exec qemu-arm -L /tmp/droid -E LD_LIBRARY_PATH=/app32/py/usr/lib:/app32/ff/usr/lib -E ANDROID_DNS_MODE=local /tmp/droid/ffmpeg32 "$@"
