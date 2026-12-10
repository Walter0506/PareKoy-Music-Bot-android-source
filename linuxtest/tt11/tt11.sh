#!/bin/bash
# 0.11 .tt round trip on Linux. ttqt = TeamTalk's own qtTeamTalk utilxml.cpp built with Qt 5
# (ttqt-main.cpp); TtAndroidRead = the TeamTalk Android app's own reader; TtTool = Parekoy's TtFile.
set -x
cd /tmp/t11/tt && rm -f *.json *.tt
J="java -cp /tmp/cb11:/tmp/json.jar"
# 1. A file TeamTalk's own code writes, then Parekoy imports it.
/tmp/qttt/ttqt gen teamtalk-made.tt "TeamTalk Made" 10334 tester2 'pw&<x>' "Elle TT" /Music/ chpw
/tmp/qttt/ttqt gen teamtalk-made-local.tt "TT Made Test Server" 10333 bot botpass "TT Made Bot" / ""
$J TtTool import teamtalk-made.tt made_
$J TtTool import teamtalk-made-local.tt local_
# 2. The same file again, with that server already saved: skipped as a duplicate.
$J TtTool import teamtalk-made.tt again_ made_1.json
# 3. Parekoy exports both, then TeamTalk (PC code and Android code) reads Parekoy's file.
$J TtTool export parekoy-export.tt made_1.json local_1.json
/tmp/qttt/ttqt read parekoy-export.tt
java -cp /tmp/ttandroid TtAndroidRead parekoy-export.tt
# 4. Parekoy imports its own export: same fields back.
$J TtTool import parekoy-export.tt back_
for i in 1 2; do diff <(grep -v '"id"' $( [ $i = 1 ] && echo made_1.json || echo local_1.json )) <(grep -v '"id"' back_$i.json) && echo "round trip $i: identical"; done
# 5. The Python PC version's export.
$J TtTool import /home/sprite/android/Parekoy010/app/src/test/resources/python-export.tt py_
