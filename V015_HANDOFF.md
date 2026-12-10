# 0.15 handoff (varied autoplay, jail)
Checkpoints: android/checkpoints/v015-start-*.tgz (0.14), v015-autoplay-code.tgz, v015-jail-code.tgz
Steps:
1. [x] Study autoplay code (why same artist): Python rule = random from first half of 25-song Mix seeded by previous pick -> drifts into one artist (sim: Linkin Park -> 13x Metallica)
2. [x] Autoplay variety: ParekoyBot.chooseVaried/pickByArtist/otherArtistSeed, SongKey.artist/sameArtist, AUTO_MIX_SIZE 50, mixLists (4). Sim: linuxtest/AutoChain.java -> t15/autochain.txt
3. [x] Study Python jail + NVGT jail
4. [x] Port jail: Jail.java; wired in ParekoyBot (LOGGEDIN, JOINED, LOGGEDOUT, onText, tick, afCounts, followCheck, connectionDown); admin cmds jail/unjail/jailtime/jailed
5. [ ] Tests: live autoplay run, jail live test, full command test, screen tests, crossfade
6. [ ] h/README, build APK, share, zip

## State when the run stopped
- Code for autoplay variety + jail is written and compiles on Linux (./linuxtest/build15.sh -> /tmp/cb15).
- h text, README-android.txt (AUTOPLAY, JAIL, WHAT'S NEW IN 0.15), VERSION 0.15, versionCode 15 done.
- Listener test client: added NICK, RELOGIN steps, MYCHAN/KICKED logging.
- Jail live test script written but NOT run: linuxtest/run15jail.sh (scripts in linuxtest/t15/jail-*.txt).
  Note: LinuxRun/Listener classes are in the default package in /tmp/cb15 (check class names in $J calls).
- Autoplay chain comparison (no playback): linuxtest/t15/autochain.txt.
TODO: run run15jail.sh and check logs; live autoplay run on test server; batch regression (copy batch14.sh -> batch15 with CB=/tmp/cb15) + cmpreg vs results14; 32 screen tests; crossfade check; gradle APK build (same signing), apkshare + tunnel, source zip.
