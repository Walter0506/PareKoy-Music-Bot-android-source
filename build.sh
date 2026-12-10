#!/usr/bin/env bash
# Parekoy Music Bot - build.sh (Linux/macOS version of build.bat, same steps).
# First run: downloads Java 17, the Android SDK and Gradle into ./tools. Later runs only build.
# The APK is signed with signing/debug.keystore, checked with apksigner, and copied to ./output.
set -u
cd "$(dirname "$0")"
ROOT="$PWD"
EXPECTED_SHA=436bbb34a14a586da77fae4e66f795570c296ad92432ab302170eec330b915ef
PLATFORM=android-35
BUILD_TOOLS=35.0.0
BUILD_TOOLS_AGP=34.0.0
case "$(uname -s)" in
  Darwin) OS=mac; CMD_OS=mac ;;
  *) OS=linux; CMD_OS=linux ;;
esac
ARCH=x64; [ "$(uname -m)" = aarch64 ] || [ "$(uname -m)" = arm64 ] && ARCH=aarch64
JDK_URL="https://api.adoptium.net/v3/binary/latest/17/ga/$OS/$ARCH/jdk/hotspot/normal/eclipse?project=jdk"
CMDLINE_URL="https://dl.google.com/android/repository/commandlinetools-$CMD_OS-13114758_latest.zip"
TOOLS="$ROOT/tools"; DL="$TOOLS/downloads"; LOCAL_JDK="$TOOLS/jdk17"; LOCAL_SDK="$TOOLS/android-sdk"
OUT="$ROOT/output"; APK="$ROOT/app/build/outputs/apk/release/app-release.apk"

fail() { echo; echo "=========================================================="; echo "FAILED. $1"; echo "=========================================================="; exit 1; }

echo "Step 1 of 7: Checking the project files."
[ -f app/build.gradle ] || fail "app/build.gradle was not found."
[ -f signing/debug.keystore ] || fail "signing/debug.keystore is missing."
[ -f gradlew ] && [ -f gradle/wrapper/gradle-wrapper.jar ] || fail "The Gradle wrapper is missing."
mkdir -p "$DL"

echo "Step 2 of 7: Checking Java."
USE_JDK=""
[ -x "$LOCAL_JDK/bin/java" ] && USE_JDK="$LOCAL_JDK"
if [ -z "$USE_JDK" ] && [ -n "${JAVA_HOME:-}" ] && [ -x "$JAVA_HOME/bin/java" ] && grep -Eq 'JAVA_VERSION="(1[7-9]|2[0-9])' "$JAVA_HOME/release" 2>/dev/null; then USE_JDK="$JAVA_HOME"; fi
if [ -z "$USE_JDK" ]; then
  echo "Java 17 is not installed. Downloading it now."
  curl -L --fail -sS --retry 3 -o "$DL/jdk17.tar.gz" "$JDK_URL" || fail "Java could not be downloaded."
  rm -rf "$TOOLS/jdk-unpack"; mkdir -p "$TOOLS/jdk-unpack"
  tar -xzf "$DL/jdk17.tar.gz" -C "$TOOLS/jdk-unpack" || fail "Java could not be unpacked."
  for d in "$TOOLS"/jdk-unpack/*; do
    [ -x "$d/bin/java" ] && mv "$d" "$LOCAL_JDK"
    [ -x "$d/Contents/Home/bin/java" ] && mv "$d/Contents/Home" "$LOCAL_JDK"
  done
  rm -rf "$TOOLS/jdk-unpack" "$DL/jdk17.tar.gz"
  [ -x "$LOCAL_JDK/bin/java" ] || fail "java was not found after unpacking."
  USE_JDK="$LOCAL_JDK"
fi
export JAVA_HOME="$USE_JDK" PATH="$USE_JDK/bin:$PATH"
echo "Java found: $JAVA_HOME"

echo "Step 3 of 7: Checking the Android SDK."
USE_SDK=""
[ -x "$LOCAL_SDK/cmdline-tools/latest/bin/sdkmanager" ] && USE_SDK="$LOCAL_SDK"
if [ -z "$USE_SDK" ] && [ -n "${ANDROID_HOME:-}" ] && [ -d "$ANDROID_HOME/platforms/$PLATFORM" ] && [ -x "$ANDROID_HOME/build-tools/$BUILD_TOOLS/apksigner" ]; then USE_SDK="$ANDROID_HOME"; fi
if [ -z "$USE_SDK" ]; then
  echo "The Android SDK is not installed. Downloading the Android command-line tools."
  curl -L --fail -sS --retry 3 -o "$DL/cmdline-tools.zip" "$CMDLINE_URL" || fail "The command-line tools could not be downloaded."
  rm -rf "$TOOLS/cmd-unpack"; mkdir -p "$TOOLS/cmd-unpack" "$LOCAL_SDK/cmdline-tools"
  unzip -q "$DL/cmdline-tools.zip" -d "$TOOLS/cmd-unpack" || fail "The command-line tools could not be unpacked."
  rm -rf "$LOCAL_SDK/cmdline-tools/latest"; mv "$TOOLS/cmd-unpack/cmdline-tools" "$LOCAL_SDK/cmdline-tools/latest"
  rm -rf "$TOOLS/cmd-unpack" "$DL/cmdline-tools.zip"
  USE_SDK="$LOCAL_SDK"
fi
export ANDROID_HOME="$USE_SDK" ANDROID_SDK_ROOT="$USE_SDK"
SDKMANAGER="$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager"
if [ ! -f "$ANDROID_HOME/platforms/$PLATFORM/android.jar" ] || [ ! -x "$ANDROID_HOME/build-tools/$BUILD_TOOLS/apksigner" ] || [ ! -d "$ANDROID_HOME/build-tools/$BUILD_TOOLS_AGP" ]; then
  [ -x "$SDKMANAGER" ] || fail "Some SDK parts are missing and there is no sdkmanager."
  echo "Accepting the Android SDK licenses."
  yes 2>/dev/null | "$SDKMANAGER" --sdk_root="$ANDROID_HOME" --licenses >"$TOOLS/sdk-licenses.txt" 2>&1
  echo "Installing Android $PLATFORM and build-tools $BUILD_TOOLS."
  "$SDKMANAGER" --sdk_root="$ANDROID_HOME" "platforms;$PLATFORM" "build-tools;$BUILD_TOOLS" "build-tools;$BUILD_TOOLS_AGP" >"$TOOLS/sdk-install.txt" 2>&1
  [ -f "$ANDROID_HOME/platforms/$PLATFORM/android.jar" ] || fail "Android $PLATFORM was not installed. See tools/sdk-install.txt."
  [ -x "$ANDROID_HOME/build-tools/$BUILD_TOOLS/apksigner" ] || fail "build-tools $BUILD_TOOLS was not installed. See tools/sdk-install.txt."
fi
echo "Android SDK found: $ANDROID_HOME"
echo "sdk.dir=$ANDROID_HOME" > local.properties

echo "Step 4 of 7: Checking your code."
if command -v git >/dev/null && [ -d .git ]; then
  echo "Latest commit: $(git log -1 --oneline)"
  CHANGED=$(git status --porcelain | wc -l)
  [ "$CHANGED" -gt 0 ] && echo "You also have $CHANGED changed files that are not committed yet. They are built too."
  if [ -n "$(git remote)" ] && [ "$CHANGED" -eq 0 ] && [ -t 0 ]; then
    read -r -t 20 -p "Get the newest commits first? y or n (n in 20 seconds): " a || a=n
    [ "$a" = y ] && { git pull --ff-only || echo "The pull did not work; building the code as it is."; }
  fi
fi

echo "Step 5 of 7: Building the APK."
rm -f "$APK"
./gradlew --no-daemon --console=plain assembleRelease >"$TOOLS/build-log.txt" 2>&1 || { tail -25 "$TOOLS/build-log.txt"; fail "The build failed. See tools/build-log.txt."; }
[ -f "$APK" ] || fail "app-release.apk was not made."

echo "Step 6 of 7: Checking the signing key."
"$ANDROID_HOME/build-tools/$BUILD_TOOLS/apksigner" verify --print-certs "$APK" >"$TOOLS/apk-certs.txt" 2>&1 || fail "apksigner says the signature is not valid."
grep -qi "SHA-256 digest: $EXPECTED_SHA" "$TOOLS/apk-certs.txt" || { cat "$TOOLS/apk-certs.txt"; fail "WRONG KEY. Do not release this APK."; }
echo "The key is correct."

echo "Step 7 of 7: Copying the APK to the output folder."
VER=$(grep -m1 versionName app/build.gradle | cut -d"'" -f2)
mkdir -p "$OUT"; cp -f "$APK" "$OUT/Parekoy-$VER.apk" || fail "The APK could not be copied."
echo "=========================================================="
echo "SUCCESS. Parekoy $VER is built and signed with the right key."
echo "The APK is: output/Parekoy-$VER.apk"
echo "=========================================================="
