# Parekoy

An Android app that runs a music and media bot. It plays audio into TeamTalk
channels, with DJ mode (scheduled sets, recorded voice lines), search and
playback from YouTube, Aparat, Ahangify, Bilibili and radio streams through
yt-dlp, downloads to MP3, playlists, an equalizer, and backup/restore of its
settings. ffmpeg decodes the audio and TeamTalk carries it to the server.

## Features

The app also has two operator screens: Premium Feature and Merge Server (Bridge).

**Premium Feature** holds three tools:

- **Listen Mode** plays the bot's channel through the phone's speaker, so you can
  hear the room the bot is in. Each person is mixed separately, the volume follows
  the stream volume, and listening continues after you leave the screen.
- **Mic Talk-Through** sends the phone's microphone into the bot's channel, with
  its own gain control, so you can speak to the channel from the phone.
- **Full Server View** shows the server's channels and users as people come and go,
  with follow, move, kick, jail, voice, private message, file upload and broadcast
  message, a message box with its history, and "Announce user activity", which
  reads arrivals and departures out loud through the screen reader.

**Merge Server (Bridge)** joins two running servers into one two-way voice
conversation. Pick Server A and Server B, then Start Bridge. Bridge volume sets
the level of the audio crossing the bridge. Mute Bridge silences both directions;
Mute Server A and Mute Server B silence one direction each, so the people on
Server A are no longer heard on Server B, or the reverse, while the other side
keeps playing. Both servers must be connected before you start, and a server can
be in one bridge at a time.

Both features are enabled by values supplied at release time, so a plain clone of
this repository does not have them.

## Before you build

- **JDK 17.** The build is tested with Temurin 17.0.21. Newer JDKs are not tested.
- **Android SDK** with platform 35 and build-tools 35.0.0.
- **Gradle** comes from the wrapper (`./gradlew`, Gradle 8.13). Nothing to install.
- **Android Gradle Plugin 8.7.3** is downloaded by Gradle on the first build, so
  the first build needs network.
- **NDK:** not needed to build the app. The native libraries are prebuilt and
  committed. You only need the NDK (r30) if you rebuild TeamTalk yourself.

Two things will stop you, and neither is in the repository:

### 1. The TeamTalk 5 SDK and your own License Key

`app/libs/TeamTalk5.jar` and `app/src/main/jniLibs/*/libTeamTalk5-jni.so` are
BearWare's TeamTalk 5 SDK. They are **not** covered by this project's licence.
BearWare's SDK licence is per developer: you need your own License Key from
BearWare (<https://www.bearware.dk>) to use the SDK, including the copies in
this repository. Those copies are here so the project builds as it ships; they
do not give you a licence to use them.

### 2. The signing keystore and its passwords

Release builds are signed with `signing/debug.keystore` and read the passwords
from `signing/keystore-passwords.txt`. Neither file is in the repository. Make
your own, with your own password:

```bash
mkdir -p signing
keytool -genkeypair -v -keystore signing/debug.keystore \
  -alias androiddebugkey -keyalg RSA -keysize 2048 -validity 10000 \
  -storepass YOURPASSWORD -keypass YOURPASSWORD \
  -dname "CN=Android Debug,O=Android,C=US"

printf 'Keystore password: %s\nKey alias: %s\nKey password: %s\n' \
  YOURPASSWORD androiddebugkey YOURPASSWORD > signing/keystore-passwords.txt
```

The build reads all three values from that file and fails with a clear message
if it is missing or incomplete. There are no fallback values.

## Build

```bash
# 1. Point the build at your Android SDK (local.properties is gitignored)
echo "sdk.dir=/path/to/android-sdk" > local.properties

# 2. Substitute the two feature hashes (see below)

# 3. Build
./gradlew assembleRelease
```

Output in `app/build/outputs/apk/release/`:

- `app-universal-release.apk` — both ABIs, the file a release ships
- `app-arm64-v8a-release.apk`
- `app-armeabi-v7a-release.apk`

Unit tests: `./gradlew testReleaseUnitTest`. The hard-coded-strings test reads
the source tree, so it fails while the placeholders below are still in place.

### The placeholders in `Extras.java`

`app/src/main/java/com/parekoy/android/Extras.java` ships with:

```java
private static final String H_A = "REPLACED-AT-RESTORE-TIME";
private static final String H_B = "REPLACED-AT-RESTORE-TIME";
```

These are `sha256("pk21:" + password)` for the two feature passwords: Premium
Feature (Listen Mode, microphone, full server view) and Merge Server (bridge).
The real values are not in the repository, so a plain clone builds an app where
those two features can never be unlocked — the app compiles and runs, but no
password matches the placeholder.

To build one that unlocks them, replace both strings with your own hashes
before building, and do not commit them:

```bash
printf 'pk21:%s' 'your premium password' | sha256sum
printf 'pk21:%s' 'your merge password'   | sha256sum
```

## Layout

- `app/` — the Android app: UI, foreground service, crash and session logging,
  the Android implementation of the platform interface.
- `core/` — the bot itself in plain Java, shared with a desktop test harness:
  commands, playback, sources, TeamTalk bridging, backup and restore.
- `app/src/main/jniLibs/{arm64-v8a,armeabi-v7a}/` — `libTeamTalk5-jni.so` and
  `libparekoy_vidstab.so`.
- `app/libs/TeamTalk5.jar` — the SDK's Java bindings.
- Python, QuickJS and ffmpeg are **not** in this repository. They come from the
  `youtubedl-android` libraries declared in `app/build.gradle`, which package
  `libpython.zip.so`, `libqjs.so`, `libffmpeg.so` and `libffmpeg.zip.so` for
  each ABI. yt-dlp itself is downloaded by the app at runtime from the yt-dlp
  releases page.

## Licence

GPL-3.0. The full text is in `LICENSE`, the copyright notice is in `NOTICE`.

The TeamTalk 5 SDK is not covered by it: it stays under BearWare's SDK licence,
and your License Key is yours — you cannot redistribute it.

## Bugs and changes

Issues and pull requests are welcome. Walter Cano reviews and merges them.
