#!/bin/bash
echo "$(date +%T) $*" | cut -c1-200 >> /tmp/t24/aff32calls.txt
exec /tmp/aff32.sh "$@"
