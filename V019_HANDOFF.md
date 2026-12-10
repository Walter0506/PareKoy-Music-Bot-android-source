# Handoff: 0.17 to 0.19 (run of Nov 4, 2026)

No APK was built or uploaded in this run. 0.15 is still the user's latest install.

## Done and tested on Linux (test TeamTalk server, /tmp/cb16 build via linuxtest/build16.sh)
- 0.17: the title fix after `n` in ytm mode now shows "Electronaut - Bruno Mars Grenade". Switching back with `yt` completes a full test run (t16/ytm). The README bitrate line was measured and changed to Opus format 251, about 120-140 kbps (four songs: 120, 133, 135, 137).
- 0.18 (ParekoyBot.java, section "0.18 multi-song requests and dedications" + Track.dedication/requestGroup):
  - Bare 2-10 starts a request. 1 = just me, 2 = shared (channel takes turns, skip passes, 120 s turn timeout, host 0 cancels, "already in progress"). Confirm/c1..cN/0. Delivery 1 broadcast (falls back to the channel if refused) or 2 channel. If nothing is playing, the first song plays now; otherwise the songs go next, behind earlier requests and dedications.
  - ded / ded <name>: recipient, song, message, delivery. If nothing is playing, it plays now; otherwise it goes next. The dedication message is sent when the song starts, including on a crossfade.
  - j <s>, + / +N / + N, - / -N, t, ct. Seeking restarts the same stream at the new point, keeps x-pause, and refuses live streams. j past the end lands 1 s before the end. t and the seeks use the new Player.Session.heardPosition(), because position() read about 2.4 s ahead.
  - Unknown PM commands now reply "Unknown command. Type h for help." (the old fixed list was out of date). The h text has the new commands.
  - Tests: t18/a (solo Triple while idle, seeks, pause+seek, dedication while playing, intro on play), t18/b (dedication while idle as a broadcast, shared Quad with Tester/u1/u3 including skip, timeout, change and channel delivery; the run was cut at about 72 s by a VM drop, and everything up to that point passed), t18/c (host cancel, second shared refused, solo Double while playing, then the group plays next). All as expected.
- The test server account p2 can't send text. I made account u3 (password testpass) for tests. If the test server dies, restart it with: cd ~/android/ttsrv && setsid nohup ./tt5srv -wd ~/android/ttsrv -nd &

## 0.19: written, NOT compiled or tested
- TimeClock.java (new): Bot Clock packs in <Parekoy folder>/Bot Clock/Time, Time 1, ... Python's four clip layouts were checked against yt_streamer.pyw 3832-3900. ffmpeg concat decode.
- Player.java: say(pcm) mixes the clip over the music with the music at 15% (in the main feed and insertPaced; replays keep only the music). Plays it alone when idle or paused (idleVoiceLoop).
- ParekoyBot.java: oras/c, k/orasinterval, tm/tmN, clockTick() in the loop, saved per server (BotConfig.timeAnnounce/timePack, Platform.saveTimeAnnounce, AndroidPlatform/BotManager/ServerProfile/ServerEditActivity).
- Still to fix before compiling clockCmd to match Python: valid k values are only 0/off, 1, 5, 30, 60 (and 1h = 60); k does not need a pack; oras sends no text reply when it works; use Python's strings (lines 1070-1094: time_announce_*, time_voice_select_*), and the Python list format (3814-3831). Add k, orasinterval and tm to ADMIN_CMDS, and use the existing "Access denied" text.
- Not started: channel tools pm (with offline save and delivery on login, Python 18000-18075, 14634+), lc/ulc/tl (re-lock with join approval, 19019+), re private channel (~450 lines), gltt.

## Then
- Set VERSION = "0.19" (it still says 0.15), run the Wattpad "2. EPUB" test, build the signed APK with the same key, upload, download it in full to check, write the source zip and the README test summary.
- Checkpoints: checkpoints/src018-done.tgz (0.18 tested), checkpoints/src019-wip.tgz (this state).


## 0.19 DONE (Nov 4 run)
- Built and uploaded: /home/sprite/apkshare/ParekoyAndroid-0.19.apk (+ -source.zip), same debug key as 0.15.
- Clock fixed to match Python (k 1/5/30/60/off only, tm/tmm admin, oras silent reply), voice mixing added in Player (music at 15%, idle/paused plays alone).
- Channel tools: pm (+offline), lc/ulc/tl with Y/N join requests, gltt. NOT done: re (private channels).
- Tests: linuxtest/results19/SUMMARY.txt
