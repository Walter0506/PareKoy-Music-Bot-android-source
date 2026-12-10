#!/bin/bash
# 0.14: compile the bot core, the shared Android classes and the Linux test tools into /tmp/cb14.
cd "$(dirname "$0")/.."
rm -rf /tmp/cb14; mkdir -p /tmp/cb14
javac -nowarn -encoding UTF-8 -d /tmp/cb14 -cp app/libs/TeamTalk5.jar:/tmp/json.jar \
  core/src/main/java/com/parekoy/bot/*.java app/src/main/java/com/parekoy/android/ServerProfile.java \
  app/src/main/java/com/parekoy/android/TtFile.java linuxtest/src/*.java 2>&1 | grep -B1 -A3 "error" ; true
cp core/src/main/resources/com/parekoy/bot/* /tmp/cb14/com/parekoy/bot/ 2>/dev/null
ls /tmp/cb14/com/parekoy/bot | wc -l
