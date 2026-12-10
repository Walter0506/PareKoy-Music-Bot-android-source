#!/bin/bash
# 0.13: compile the bot core, the shared Android classes and the Linux test tools into /tmp/cb13.
cd "$(dirname "$0")/.."
rm -rf /tmp/cb13; mkdir -p /tmp/cb13
javac -nowarn -encoding UTF-8 -d /tmp/cb13 -cp app/libs/TeamTalk5.jar:/tmp/json.jar \
  core/src/main/java/com/parekoy/bot/*.java app/src/main/java/com/parekoy/android/ServerProfile.java \
  app/src/main/java/com/parekoy/android/TtFile.java linuxtest/src/*.java 2>&1 | grep -B1 -A3 "error" ; true
cp core/src/main/resources/com/parekoy/bot/* /tmp/cb13/com/parekoy/bot/ 2>/dev/null
ls /tmp/cb13/com/parekoy/bot | wc -l
