# Parekoy Android 0.20 handoff

Built, tested on Linux, and uploaded. ParekoyAndroid-0.20.apk (versionCode 20) and
ParekoyAndroid-0.20-source.zip are in /home/sprite/apkshare and shared through the cloudflared
tunnel on port 8899 (link in /home/sprite/apktunnel.log). Same signing certificate as 0.15/0.19
(SHA-256 436bbb34...). Not tested on a real phone.

## Changes
- Jail.java: the filter file is found by name without case or a doubled .txt (filter.txt, Filter.txt,
  filter.txt.txt, filtermessages.txt), in the Parekoy folder or its playlist folder; decoded as UTF-8
  with or without a BOM, UTF-16 (with or without a BOM), else windows-1252; commas split entries
  like Python; loaded again within 5 s when it changes; every load logs "Filter: ..." with the count
  and path, or why nothing loaded (no file, no All files access). Admin command `filter` /
  `filter reload`, which also warns when the bot's account can't move users.
- BotConfig.sharedDir / storageAccess come from Storage in BotManager (for the messages).
- strings.xml storage_hint mentions filter.txt and Bot Clock.
- YouTube Live: YouTube.wantsLive/liveSearch (YouTube search with its Live filter, sp=EgJAAQ%3D%3D,
  then at least half the other words in the title or channel), used in resolveRequest before the
  ytm branch; channel /live links count as single videos; the date yt-dlp adds after a live title
  is removed; Player gets a fresh link when a live stream drops (up to 10 in a row) and ends the
  song when YouTube says it's not live anymore. Test option -Dparekoy.test.liveCut=N forces a drop.

## Tests (linuxtest/t20)
- run20filter.sh: no file, then Filter.txt.txt in UTF-16 with a BOM and CRLF loaded without a
  restart, PM caught, filter.txt (UTF-8 BOM) added and taken first, filter reload.
- live0/live1/live2 logs: link, search, channel /live link, ytm-mode search, a non-live search with
  "live" falling back to the normal search, and a forced drop with no silence.
- Regression: batch20all.sh (the machine was restarted halfway; batch20b.sh resumed it). Crossfade
  needs the tone server: cd /tmp/tones && python3 -m http.server 8099 --bind 127.0.0.1.
- After a VM restart: restart tt5srv (cd ~/android/ttsrv && setsid nohup ./tt5srv -wd ~/android/ttsrv -nd &),
  the tone server, and ~/apkserve.sh plus ~/apkkeepawake.sh (the tunnel link changes).

## Not done
- `re` (private channels), still left out from 0.19.
