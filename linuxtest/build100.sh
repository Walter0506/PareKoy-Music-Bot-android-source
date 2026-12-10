#!/bin/bash
# 1.0: compile the bot core, the shared Android classes and the Linux test tools into ${CB:-/tmp/cb100}.
cd "$(dirname "$0")/.."
rm -rf ${CB:-/tmp/cb100}; mkdir -p ${CB:-/tmp/cb100}
javac -nowarn -encoding UTF-8 -d ${CB:-/tmp/cb100} -cp app/libs/TeamTalk5.jar:/tmp/json.jar \
  core/src/main/java/com/parekoy/bot/*.java app/src/main/java/com/parekoy/android/ServerProfile.java \
  app/src/main/java/com/parekoy/android/TtFile.java linuxtest/src/*.java linuxtest/AutoChain.java 2>&1 | grep -B1 -A3 "error" ; true
cp core/src/main/resources/com/parekoy/bot/* ${CB:-/tmp/cb100}/com/parekoy/bot/ 2>/dev/null
ls ${CB:-/tmp/cb100}/com/parekoy/bot | wc -l
