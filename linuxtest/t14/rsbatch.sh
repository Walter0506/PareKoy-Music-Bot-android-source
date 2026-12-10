#!/bin/bash
cd "$(dirname "$0")/.."
./run14r.sh rsmid t14/rsmid.txt 95 "-Dadmins=tester"; echo done rsmid
./run14r.sh rsxf t14/rsxf.txt 130 "-Dadmins=tester"; echo done rsxf
./run14r.sh rsradio t14/rsradio.txt 85 "-Dadmins=tester"; echo done rsradio
echo ALLDONE
