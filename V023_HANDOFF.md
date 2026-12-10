# Parekoy Android 0.23 handoff

Goal: (1) pause the music while nobody else is in the bot's channel, copied from Python 3.3
(/home/sprite/out/yt_streamer.pyw: _autopause_loop, _count_human_users_in_channel);
(2) no ducking when the time is spoken (0.19-0.22 turned the music down to 15%).
Checkpoint before starting: checkpoints/src023-start.tgz (= 0.22 done).

## Changes
- ParekoyBot.autoPauseTick / othersInChannel: first check 5 s after connect, then every 3 s.
  Counts everyone in the bot's channel except the bot itself (other bots count, as in Python's
  _count_human_users_in_channel, which only skips its own user ID); if TeamTalk can't say, 1.
  Empty + playing -> player.setPaused(true), autoPaused, status "⏸ title" (refreshStatus).
  Someone in + autoPaused -> setPaused(false): goes on from the same spot.
  Differences from Python (which toggles mpv's pause): a song paused with x isn't touched;
  a new song / x / p / s clears autoPaused (Python clears it on a new song), and if the channel
  is still empty the next check pauses again.
- Player: VOICE_DUCK 1.0 (was 0.15); mixVoiceInto leaves the music after the voice untouched and
  soft-limits (tanh above 24576) instead of hard clipping. Player.softLimit.
- Version 0.23 / versionCode 23; README: version line, time announcement wording, new
  "EMPTY CHANNEL PAUSE" section. Help text (in-app) unchanged apart from the version.

## Tests (linuxtest/t23)
- run23ap.sh -> t23/ap: bot moved to /AP23/, u1 the only one there, leaves and comes back.
- run23clock.sh -> t23/clock (0.23) and t23/clock22 (CB=/tmp/cb22old, 0.22 build) with a 440 Hz
  tone as the song (tone server on 127.0.0.1:18990, /tmp/t23web); clock23_analyze.py gives levels.
- /tmp/mix23/Mix23Check.java: mixing unit check.
- batch23all.sh -> t23/batch23all.out (0.15-0.22 checks), screen tests 46/46.
- Results: t23/RESULTS.txt.

## Delivery
/home/sprite/apkshare/ParekoyAndroid-0.23.apk + -source.zip. The tunnel had died; restarted
cloudflared, new link in ~/apktunnel.log (old one in ~/apktunnel.old.log).

## YouTube Live fix (added mid-task)
User error: "Error opening input files: Invalid data found when processing input" for every live.
Cause: the APK's ffmpeg 7.1.1 hls demuxer refuses YouTube live segments (AAC named seg.ts,
extension_picky). Fix: Player.looksHls (hls_playlist / hls_variant / .m3u8) -> "-f hls -extension_picky 0".
Phone ffmpeg runnable on Linux: /tmp/aff.sh (qemu-aarch64 + /tmp/droid bionic runtime from
termux-docker aarch64 + APK libs in /tmp/droid/app). LinuxRun takes -Dffmpeg=/tmp/aff.sh.
Kapamilya Online is geo-blocked on this machine. Python has the same failure with ffmpeg 7.1.1.
