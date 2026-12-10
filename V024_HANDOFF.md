# Parekoy Android 0.24 handoff

## qq (Python 3.3 quit)
Python (out/yt_streamer.pyw): qq, quit, qt, exit, global_qt all map to "quit"; admin_cmds has quit
(non-admin gets "⛔ Access denied."). Handler: reply "👋 Bot stopping.", self.stop() (0.25 s sleep, logout,
disconnect, no reconnect), then a thread sleeps 2 s and os._exit(0) ends the whole program.
Android: ParekoyBot case "qq"/"quit"/"qt"/"exit"/"global_qt" (admin + known sets): reply
"\uD83D\uDC4B Bot stopping." (bmp() drops the wave like every non-BMP emoji, so it shows "Bot stopping."),
quitRequested=true, after(250, shutdown). shutdown() ends with: sleep 2 s, pf.quitApp().
Platform.quitApp() -> AndroidPlatform -> Events.quit() -> BotManager.quitApp(name): exitAll(8000)
(every server logged out, same as Exit), finishAndRemoveTask on all app tasks, then quitProcess
(killProcess). Once only (quitting flag). LinuxRun.quitApp prints QUIT_APP and exits.
README: commands table line + "QUIT (qq)" section; in-app help has a qq line.

## 32-bit + 64-bit in one APK
- app/build.gradle abiFilters 'armeabi-v7a', 'arm64-v8a'; versionCode 24, versionName 0.24.
- TeamTalk: built tt5src for armeabi-v7a (Build/build-android-armeabi-v7a, ~/android/tt_cfg.sh armeabi-v7a,
  logs ~/android/tt_armv7*.log), stripped into app/src/main/jniLibs/armeabi-v7a/libTeamTalk5-jni.so.
  Same source and version as the arm64 one; 153 JNI exports, identical list.
- ffmpeg/ffprobe/python/qjs and their zipped libs: the dependency already had armeabi-v7a; abiFilters
  now packs them. APK has the same 8 lib names in both ABI folders.
- APK 105,411,204 bytes (0.23: 59,285,937). Same signing cert as 0.23.

## 32-bit checks under qemu-arm (/tmp/droid = termux-docker runtime, has system/lib 32-bit bionic)
- /tmp/aff32.sh: APK's 32-bit ffmpeg + /tmp/droid/app32 libs. ffmpeg 7.1.1, aac/mp3/opus decoders.
- Live: without -extension_picky 0 -> exact user error; with it -> clean audio. Full bot run with
  -Dffmpeg=/tmp/aff32.sh (run19gr.sh live24arm32 t23/live2.txt): /tmp/t19g/live24arm32.*
- 32-bit python runs (python32, yt_dlp from ~/.local) and qjs runs.
- TeamTalk 32-bit: ~/android/arm32tt/tt32test.c (C test, NDK armv7a clang) + sles_stub.c (fake
  libOpenSLES with an engine that has no devices; a stub that returns failure crashes TeamTalk's init,
  on 64-bit too, so it's the stub, not the lib). Connects, logs in, joins, answers ping, sends a 5 s tone.
  dl.c dlopens libTeamTalk5-jni.so (32 and 64) and finds JNI_OnLoad.

## Tests (linuxtest/t24)
- run24qq.sh (qq1: non-admin qq/quit/exit/global_qt denied, admin qq in PM; qq2: admin qt in channel).
- QuitTest (Robolectric): qq stops everything then closes once. Screen tests 48/48 (46 + 2).
- batch24all.sh -> t24/batch24all.out (0.15-0.23 checks + run24ap + run24clock).
- Results: t24/RESULTS.txt.

## Delivery
/home/sprite/apkshare/ParekoyAndroid-0.24.apk + -source.zip, same tunnel (~/apktunnel.log).
