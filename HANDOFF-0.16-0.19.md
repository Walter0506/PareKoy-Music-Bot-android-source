# Handoff: combined build 0.16-0.19 (not built yet)
Tree: /home/sprite/android/Parekoy016 (copied from Parekoy010 at 0.15). Version is still 0.15 in the code; bump to 0.19 / versionCode 19 when the final build is made. Use the same signing key.
Done and tested on Linux (t16/pause-a, pause-b, move): 0.16 x/pause, bare p (resume/restart), br/bring/rb/rootmove, rv. Also the Wattpad label now says EPUB (the wp16 test was not run).
0.17 written: ss/stop_all, ytm/yt (worker ops ytmsearch/ytmauto in ytworker.py, setting saved per server). Test t16/ytm partly passed; the fix that keeps the "Artist - Song" title for n/b results compiles but was not re-run. yt switch and Premium quality not verified.
Not started: 0.18 multi-song requests (Python 15211-15720) + ded, j/+/-/t seeking; 0.19 channel tools + time announcements (sound folder in Parekoy folder).
Run tests with setsid (exec timeouts kill child processes). Compile with linuxtest/build16.sh into /tmp/cb16.
