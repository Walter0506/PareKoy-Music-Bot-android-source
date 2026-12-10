# Parekoy Android 0.22 handoff

Goal: Merge Server (Bridge) in More options, right after Setup Equalizer, copied from Python 3.3
(py33ref/yt_streamer.pyw: on_enable_merge_server, MergeServerDialog, BotManager.start_bridge /
stop_bridge / set_bridge_volume / toggle_bridge_mute).

Checkpoint before starting: checkpoints/src022-start.tgz (= 0.21 done).

Changes
- MainActivity.showMoreOptions: Import/Export, Setup Equalizer, Merge Server (Bridge). The Merge Server
  button on the main screen (0.21) is gone.
- Extras.openMerge: Python's "Notice" (Premium Feature. Ask the developer for the password.), then
  "Password Required" / "Enter password:", only the Merge Server password (hash), wrong = "Access Denied" /
  "Incorrect password.". The right password is remembered (K_B, same key as 0.21's 30-tap unlock), so
  after that the item goes straight on. Then Python's two-running-servers check. The 30-tap prompt still
  takes both passwords; the Merge one now goes through the same two-server check instead of a main button.
- MergeActivity: Python's title, intro, Note box on open, " [already bridged]" tags, status texts
  ("Status: BRIDGED with 'x'." + " (Muted)"), "Bridge Volume is N%:", Start/Stop Bridge, Mute Bridge
  (disabled unless bridged), Close, Python's message boxes. Note text without the virtual-cable part.
- Premium (core): bridge volume and mute are per bridge (were global), new bridge starts at 20, mute shows
  volume 1 like Python, Python's error texts and log lines. While muted, the slider only sets the volume
  Unmute returns to (Python live-applies it, which unmutes the sound while the box stays ticked).
- BotManager.stop: takes a bridge down first, like Python.
- Version 0.22 (versionCode 22). README version line only; no premium wording added.

Tests
- Screen tests: app/src/test (MergeMenuTest new, 6 tests). Passwords from PK21_PW_A/B env vars
  (extracted from the Python source into /tmp/pw.env, never printed).
- linuxtest/run22premium.sh -> t22/premium (bridge volume/mute/stop timeline, tones).
- linuxtest/batch22all.sh -> t22/batch22all.out (0.15-0.21 checks). Results: t22/RESULTS.txt.
