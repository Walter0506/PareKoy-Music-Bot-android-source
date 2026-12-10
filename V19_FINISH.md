# 1.9 finish run (task after 970705b4) - state

Done in this run:
- i18n/app_catalog.py (screen texts -> res/values-xx), i18n/write_bot.py (bot catalog -> core/src/main/resources/com/parekoy/bot/i18n, langs.txt),
  i18n/overrides.json (hand lines for fil/fa, most-seen messages). Drops translations that lose {n}/%n$s, change `commands` or help command
  prefixes, add non-BMP chars, contain NLLB's U+2047 unknown mark, or drop a brand name (Filo, Ahangify, YouTube...). Hidden premium wording never translated.
- Lang.java: attachBaseContext(Lang.wrap) on every activity + BotService; supportsRtl in the manifest; Language in More options (item 10,
  MainActivity.showLanguage, "Phone language" first); per-server "Bot language" spinner in ServerEditActivity (ServerProfile.language, json "language").
- TtFile import notes translated at display (MainActivity) via Lang.ui. BotManager.appContext() renamed context() (clash).
- Languages19Test (11 tests): bot catalog complete in every language, placeholders, BMP, commands, screen texts, fallback, server language,
  screens in en/fil/fa(RTL)/ar(RTL)/zh-CN/ru, override setting. Old tests updated for 1.9 and the 10-item menu; GeminiLiveMockTest waits for its port.
- Full app unit tests: 116 run, 0 failed, 4 skipped (with 24 languages).
- Linux bot runs (linuxtest/t190, run190.sh, -Dlang=xx): fa, fil, English fallback, Filo search/nn/bb/pasted link, ffmpeg crash after
  full decode (/tmp/ffcrash.sh) treated as normal end.

Translation: /home/sprite/mt (queue2.sh, NLLB 600M for the 50 other languages; 1.3B for the 24 main). Cache -> i18n/mt_cache.

To finish: bash i18n/finish190.sh (catalogs, tests, release build, version.json, source zip in /home/sprite/out190), then upload APK and zip
to Gofile (curl -F "file=@..." https://upload.gofile.io/uploadfile). If fewer than 74 languages ship, change "about 75 languages" in
ParekoyBot.helpText (New in 1.9 line) - but that line's translations are keyed on the exact English.
