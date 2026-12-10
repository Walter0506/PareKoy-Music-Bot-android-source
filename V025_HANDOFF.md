# Parekoy Android 0.25 handoff

Built on 0.24. One change: `s` now does what Python's `s` does.

## What was different
- Python `s` (cmd "stop" -> engine.stop()): mpv stops the song. Because mpv was playing, it goes
  idle and fires on_playback_ended -> PlaylistManager.next(): in mode 2 (once) the song that was
  playing is popped from the queue and the next one starts (mode 1 moves on, mode 4 wraps, mode 3
  restarts the same song; a u-link's saved queue comes back). engine.stop() has already cleared
  last_played_url, so autoplay never picks a song after s. With nothing playing, mpv is already idle
  and nothing happens beyond the reply. Reply: "⏹ Playback stopped." Anyone can use it.
- Android 0.24 `s` stopped the player and set current = null, but never called the end-of-song
  path, so the song stayed in the queue (with ▶) and nothing else played until p/pq.

## The change (core/.../ParekoyBot.java)
- case "s"/"stop" -> stopSong(reply). If a song/station/live was playing: same stop as before,
  reply, then pmNext() -> notifyComingUp (PM, as on a normal song end) -> playItem; if the queue is
  empty, restoreInterrupted() when a u link had saved a queue, otherwise stay stopped (no autoplay).
- Help line and README line for s updated (they said "the queue stays").
- VERSION 0.25, versionCode 25. Same debug signing key, same native libs as 0.24.

## Known remaining difference
- Python: pause carries over. `x` then `s`: the next song loads but stays paused (mpv pause
  property persists) and is silent until `x`. Android: Player.play() clears the pause, so the next
  song is heard at once (same as Android's other song starts). Left as is; ask the user.
- Not s: Python doesn't queue direct .mp3 links with q ("No results found"), and radio sits in
  Python's queue but not Android's. Both older differences; the outcome of s is the same.

## Tests (linuxtest/t25)
- s25.txt / s25b.txt: same script, same times, Python (~/nocab/bt/s25_test.py, the real
  yt_streamer.pyw from /home/sprite/out, on the Linux TeamTalk server) and Android (run25s.sh).
  Python logs /tmp/s25py_a.log, /tmp/s25py_b.log; Android t25/sA, t25/sB. Playlist "A S25"
  (6 items) in both playlist folders.
- batch25all.sh -> t25/batch25all.out (0.15-0.24 checks + empty channel + clock + qq). 0.24
  results kept in /tmp/v024snap and linuxtest/t24_v024_backup.
- Screen tests 48/48 (needs /tmp/pw.env for the 4 premium ones).
- Results: t25/RESULTS.txt.

## Delivery
/home/sprite/apkshare/ParekoyAndroid-0.25.apk + -source.zip, same tunnel (~/apktunnel.log).
