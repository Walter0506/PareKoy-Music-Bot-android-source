# 0.14 handoff (AI, lyrics, restart resume)

Source: /home/sprite/android/Parekoy010 (VERSION 0.14, versionCode 14). Tests: linuxtest/t14, results in /tmp/t14r and linuxtest/results14.

Done in code:
- Ai.java + PyNet.java: Python _ask_gemini copied (free Gemini URL, no key, 20 s timeout, 3 tries, reply_long copied line for line). `ai` command added.
- Lyrics.java: Genius > Musixmatch > Lyrics.ovh copied from Python; `ly`/`lyrics` with source choice, delivery 1 upload / 2 email / 3 Telegram, cancel; lastSearchQuery from `p`. Mailer.sendLyricsEmail added.
- rs: song only pauses (no player.stop), queue/mode kept; Player replays the audio listeners had not heard yet (TeamTalk held ~3.5 s ahead) and dropQueued() empties TeamTalk's queue before logout.
- h and the lock list have ly/ai.

Tested so far (Linux):
- rsmid (first build with replay): 154 half-second steps, 0 position jumps across rs.
- rsxf: crossfade continued through rs, both songs' positions continuous, 0 jumps after.
- rsradio: radio audio came back after rs.
- Lyrics: same artist/title/sources/logs as Python on 10 stand-in cases (real Genius pages); real sites: Genius and Musixmatch give 403 (Cloudflare) from this machine, Lyrics.ovh works but gives different text between calls.
- AI real endpoint: answers take 20-47 s, so Python's 20 s timeout often fails (Python itself too).

Left to do:
1. After batch2 ends (t14/batch2.sh: rs tests again, lystand, aistand, aireal) rebuild with ./linuxtest/build14.sh (Lyrics WS regex change and FileOutputStream change are not compiled/tested yet) and rerun batch2.
2. Check chat replies of lystand/aistand against results14/ai/py_standin.txt.
3. Full earlier command test (batch13.sh as 14) and the 32 screen tests.
4. README-android.txt sections for ly, ai and rs; build signed APK, apkshare + tunnel, download check, source zip.


=== Finished Tue Nov  3 07:16:08 PM UTC 2026 ===
0.14 built and delivered: ~/apkshare/ParekoyAndroid-0.14.apk (versionCode 14, same cert as 0.13), ~/apkshare/ParekoyAndroid-0.14-source.zip. Test summary: linuxtest/results14/TESTS-0.14.txt.
