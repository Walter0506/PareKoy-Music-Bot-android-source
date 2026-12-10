# Parekoy Android 1.8 handoff

- Built 2026-11-12, versionCode 180, same signing key as 1.0-1.7. APK https://gofile.io/d/Gdmh35KL, source https://gofile.io/d/G2xQFjbR, version.json in /home/sprite/apk18. Commit 8ac3d37.
- New: gm/gemini voice chat (GeminiLive, model gemini-3.8-live). Tested against linuxtest/t18/gemmock.py (GeminiLiveMockTest), not with a real key.
- Fixed in the mock test: after a goAway the client reconnected in a loop until goAwayAt passed (goAwayAt never cleared).
- Crash reports (A04s): CrashLog.noteRun saves pid+version per run (setProcessStateSummary + logs/runs.txt); reports say "Crashed in" (version that crashed) and "Report written by". Records older than firstInstallTime are ignored; LAST_EXIT committed before the report. PACKAGE_UPDATED / USER_REQUESTED / USER_STOPPED / EXIT_SELF / PACKAGE_STATE_CHANGE are never crashes. "recoverable_crash" (GWP-ASan, Android 14) labelled as a memory error the app survived. SessionLog keeps 3 earlier runs, matched by pid.
- Slow first open: the yt-dlp update check held BotManager.class, the same lock as BotManager.get(), so the screen waited for GitHub (8 s on the A04s). Now a separate TOOLS lock. Exit-record check runs off the main thread (MainActivity.checkExitRecords).
- Tests: 94, 4 skipped, 0 failed (CrashReport18Test 10, GeminiLiveMockTest 2).
- Not in 1.8: the Ahangify 404 fix and Ahangify debug log.
