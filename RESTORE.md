# Restoring and building this source

Sanitized source history of the Parekoy Android app (`com.parekoy.android`), exported
from a private working repository so it can live in a private GitHub repo. Three
things were removed on purpose and have to be supplied locally before a build
will produce a signed APK. The app's applicationId is `com.parekoy.android`; the shared bot
code it builds on lives in the `com.parekoy.bot` package under `core/`.

## 1. The signing key (removed)

The original repository tracked `signing/debug.keystore` and
`signing/keystore-passwords.txt`. Neither is here, and `signing/` is ignored.

To build a signed APK you need the keystore kept outside this repository:

1. Put the keystore at `signing/debug.keystore`.
2. Put the passwords where the Gradle signing config reads them, in
   `signing/keystore-passwords.txt` or as environment variables.
3. Confirm it is the right key. The certificate SHA-256 must be
   `436bbb34a14a586da77fae4e66f795570c296ad92432ab302170eec330b915ef`.
   Check with `keytool -list -v -keystore signing/debug.keystore`, or let
   `build.sh` check it, which it does on every run.

A different key still builds, but Android will refuse it as an update over any
installed copy.

## 2. The two hidden-feature gate hashes (replaced with a placeholder)

`app/src/main/java/com/parekoy/android/Extras.java` holds two constants, `H_A`
(Premium Feature, which opens Listen Mode) and `H_B` (Merge Server). They are
SHA-256 hashes of the two passwords, salted with the prefix `pk21:`. Both were
exported as the placeholder `REPLACED-AT-RESTORE-TIME`, because a hash of a short
typed password can be cracked offline and does not belong in a repository.

The app builds and runs with the placeholders. The two hidden features stay
locked, and typing anything into the password box is denied.

To restore them, set each constant to the hash of its password. Either call
`Extras.hash("the password")`, or compute it directly:

    printf 'pk21:%s' 'THE-PASSWORD' | sha256sum

Paste the 64 hex characters into the constant. Keep those passwords wherever the
signing passwords are kept, not in this repository.

## 3. Generated output and local config (never tracked here)

`build/`, `.gradle/`, `*.apk`, `*.aab`, `local.properties` are ignored. The SDK
path belongs in `local.properties`, which each machine writes for itself.

## 4. One saved test fixture removed from the history

`linuxtest/results14/lyreal/py_02.json` was removed from every commit. It was a saved
output of a 0.14-era lyrics test, and the lyrics text it captured ends with a credit
line carrying two unrelated people's email addresses. Nothing reads it: no script or
test refers to `results14/lyreal`, and the lyric test that produced it writes its
output to /tmp. Removing it changes every commit hash; the order, dates, messages and
every other file are unchanged.

## Build prerequisites

- JDK 17
- Android SDK with build-tools and a platform matching `compileSdk`
- The Gradle wrapper is in the tree, so `./gradlew` works offline once the SDK
  and dependencies are cached

Build everything with:

    JAVA_HOME=/path/to/jdk17 ANDROID_HOME=/path/to/android-sdk ./build.sh

`build.sh` runs the full pipeline: compile, unit tests, package, sign, and a
certificate check.

Note for anyone touching shrinking: R8 is deliberately off. Enabling it renamed
commons-compress internals, and `ExtraFieldUtils` resolves classes by name, which
broke the first-run yt-dlp and ffmpeg unpack. `proguard-rules.pro` stays in the
tree unused.

## Versions represented in this history

| version | versionCode | commit subject |
|---------|-------------|----------------|
| 1.9.29  | 229 | source as shipped, before the 2.x work |
| 2.0     | 234 | baseline |
| 2.0     | 235 | fix first-run unpack of yt-dlp and ffmpeg |
| 2.0     | 235 | revert R8 (same versionCode, follow-up commit) |
| 2.0     | 236 | DJ stops repeating songs |
| 2.1     | 237 | remove AudioVault |
| 2.1     | 238 | DJ never stops for lack of material |
| 2.1     | 239 | ask GitHub for the newest release, not the latest pointer |
| 2.2     | 240 | version-name bump plus yt-dlp lookup cleanup |

Commit dates are the originals from the working repository. The tree of each
commit is the original tree with `signing/` removed, the ignore list extended,
and the two gate hashes replaced.
