# 1.9 work in progress (not built, not tested as an APK)
Done in code:
- ffmpeg closing crash: native/vidstab_stub (stand-in libvidstab.so, built to app/src/main/jniLibs as libparekoy_vidstab.so;
  no-op omp_destroy_lock). AndroidPlatform puts it first on LD_LIBRARY_PATH, falls back if ffmpeg won't link.
  Reproduced on arm64 (Android 14 linker/libc from the arm64-v8a-34 system image, under qemu-user): stock package
  crashes SIGSEGV at exit; with the stand-in it exits 0 with identical audio output (md5 matched).
- Player: -progress pipe:2 end marker; crash after "progress=end" = normal end; stop uses SIGKILL.
- CrashLog/Tombstone: ffmpeg child crashes classified, closing crashes grouped into one quiet line, no report screen.
- I18n.java (bot message lookup, RLM marks for RTL), ParekoyBot.send/broadcast/announce go through tr(); AI replies RAW.
- BotConfig.language (per server), Platform.botLanguage, Lang.java (app setting + phone language), ParekoyApp wraps context.
- Filo.java + fl/filo command, nn/bb, links; help + What's new 1.9; version 1.9 / 190.
Not done:
- i18n resources: write core/src/main/resources/com/parekoy/bot/i18n/en.txt + <lang>.txt from i18n/en_bot.tsv and
  i18n/mt_cache (NLLB-200 machine translations; 24 main languages finished, the other 50 were still running).
- res/values-xx/strings.xml translations for the 261 app strings; ~120 hard-coded screen strings to wrap in Lang.ui().
- Activities need attachBaseContext(Lang.wrap(base)); Language picker in More options and Edit server; supportsRtl.
- Key/placeholder test, build, apksigner check, Linux TeamTalk tests (Filo Persian search, fa/fil replies), Gofile upload.
