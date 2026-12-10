# 0.21 handoff (hidden extras, 30 taps on the About version line)

Start: checkpoints/src021-start.tgz (= 0.20). Work in progress: checkpoints/src021-wip.tgz.

Python premium = two menu items, each with its own password, asked every time (not saved):
- "Premium Feature": Listen Mode (speaker, volume 1-100 cubic), Mic Talk-Through (gain 0-500%), Show Full Server (server browser: join channel, follow, move, kick channel/server, jail/release/edit, unsubscribe voice, PM panel + history, upload file, broadcast, announce user activity).
- "Merge Server (Bridge)": two-way voice bridge between two running servers, volume default 20, mute.
None of these are Spotify/games/xn/ph, so nothing had to be left out.

DONE and tested on Linux (linuxtest/run21premium.sh, two servers 10333 + 10334 in /home/sprite/android/ttsrv2):
- core: LiveMix.java, Premium.java, hooks in ParekoyBot (premium field, postTask etc.), Jail.entries(), Player live mixing + liveHold (keeps the song queue at ~0.4 s while mic/bridge is on). Per-user audio blocks (TeamTalk's muxed stream contains the bot's own sound -> echo; fixed).
- PremiumTest: 30 passed, 1 failed (upload: leftover file from run 1; file name now unique, not re-run). Recordings: mic alone and over music heard; bridge both ways at -27 dBFS, no echo, mute silent.

NOT DONE:
- Android screens: ListenActivity, MergeActivity, ServerViewActivity, ListenSpeaker (AudioTrack), MicReader (AudioRecord) do not exist yet (Extras.java and MainActivity refer to them, so the app does not compile now).
- Extras.java written (hashes, 30-tap counter with 4 s gap, password box). MainActivity: About lines all clickable, version counts taps, extras buttons after unlock. Needs R.id.about_version in res/values/ids.xml.
- Manifest: RECORD_AUDIO, FOREGROUND_SERVICE_MICROPHONE, service type mediaPlayback|microphone; BotService mic type switch.
- Remove DEBUG_LIVE log or leave off; version bump to 0.21; screen tests for the unlock; regression runs; signed APK, upload, source zip.
- Wed Nov  4 05:18:58 PM UTC 2026: screens written, compiles (checkpoints/src021-screens.tgz). Next: screen tests, regression, build.

## Status (end of 0.21 run)
0.21 is built, signed with the same key as 0.15/0.19/0.20 and uploaded. Screens written: ListenActivity (Premium Feature), MergeActivity (Merge Server), ServerViewActivity (Full Server View), ListenSpeaker, MicReader, BotService microphone type. Jail.java list()/entries() went back to the test-scaled minutes. Results: linuxtest/t21/RESULTS.txt. Not tested on a real phone.
