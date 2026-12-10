# Parekoy Android 1.0 handoff

Version 1.0 (versionCode 100). Base: 0.26 (git commit "base 0.26").

In 1.0
- Logs in as client name "Parekoy Version 1.0" (TeamTalk's Version field stays the SDK's 5.19.0).
- Fast "Now Playing": sent as soon as the quick search or the YouTube title returns; corrected title when the loaded song differs. Live words still reply when the stream starts.
- Search skips a channel or playlist that comes first.
- `j` while paused keeps the pause.
- gltt .tt file removed after 3 minutes (reply + help line).
- Auto-delete retries after a reconnect, up to 30 minutes.
- Leftover upload files (MP3, dlp folders/zips, .tt) cleared at startup.
- ffmpeg always closed after a playback error.

Tests
- Reply times: linuxtest/t100/lat.txt; base = 0.26, lat3/lat4 = 1.0; Python: /home/sprite/nocab/lat/lat_test.py -> /tmp/latpy1.out.
- Fixes: t100/fix.txt -> fix2 (timers shortened: tt 30 s, mp3 40 s, zip 55 s); clean.txt -> clean (startup clean-up).
- Screen tests: 50/50. The premium tests need PK21_PW_A/B from /tmp/pw.env, and gradle needs --rerun to
  pick up the env (test task isn't keyed on env vars). Without them 4 tests skip; not a 1.0 change.

Delivered: /home/sprite/apkshare/ParekoyAndroid-1.0.apk + -source.zip, same tunnel (~/apktunnel.log).
