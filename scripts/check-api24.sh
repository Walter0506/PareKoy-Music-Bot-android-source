#!/usr/bin/env bash
# Compiles the app's own sources against the real Android 7.0 (API 24) android.jar.
#
# A CHECK ONLY: nothing it produces is ever shipped. Its whole purpose is that anything newer than
# API 24 fails here, by name, before a release, instead of reaching a phone on Android 7.
#
# Code that is properly behind a Build.VERSION guard still shows up as an error, because the
# compiler cannot see the guard. Those are listed in scripts/api24-allow.txt, one per line, each
# with the reason it is safe and where the guard is. Anything not on that list fails the check.
#
# Run it after a build, since it needs the generated R.jar and the dependency jars:
#   ./scripts/check-api24.sh
set -u
cd "$(dirname "$0")/.."
ROOT=$PWD

SDK=${ANDROID_HOME:-$ROOT/tools/android-sdk}
JAVA=${JAVA_HOME:-$ROOT/tools/jdk17}
JAVAC=$JAVA/bin/javac
JAR=$SDK/platforms/android-24/android.jar
ALLOW=$ROOT/scripts/api24-allow.txt
OUT=$ROOT/build/api24-check
GRADLE_HOME=${GRADLE_USER_HOME:-$HOME/.gradle}

fail() { echo; echo "FAILED: $1"; exit 1; }

[ -x "$JAVAC" ] || fail "javac not found at $JAVAC (set JAVA_HOME, or put a JDK 17 in tools/jdk17)"
[ -f "$ALLOW" ] || fail "the allowlist is missing: $ALLOW"

if [ ! -f "$JAR" ]; then
  echo "Android 24 (Android 7.0) is not installed; installing it into $SDK."
  SDKMANAGER=$SDK/cmdline-tools/latest/bin/sdkmanager
  [ -x "$SDKMANAGER" ] || fail "no $JAR and no sdkmanager to install it. Install \"platforms;android-24\"."
  yes 2>/dev/null | "$SDKMANAGER" --sdk_root="$SDK" "platforms;android-24" >/dev/null 2>&1
  [ -f "$JAR" ] || fail "could not install Android 24. Install \"platforms;android-24\" by hand."
fi

R_JAR=$(ls app/build/intermediates/compile_and_runtime_not_namespaced_r_class_jar/release/*/R.jar 2>/dev/null | head -1)
[ -n "$R_JAR" ] || fail "no generated R.jar yet: run ./gradlew :app:assembleRelease once, then this check"

mkdir -p "$OUT"
rm -rf "$OUT/classes"
mkdir -p "$OUT/classes"

DEPS=$(find "$GRADLE_HOME/caches/transforms-"* "$GRADLE_HOME/caches/modules-2" -name '*.jar' 2>/dev/null | grep -v -- '-sources' | tr '\n' ':')
for j in app/libs/*.jar core/libs/*.jar; do [ -f "$j" ] && DEPS="$j:$DEPS"; done

AAR_DIR=$OUT/aars
if [ ! -d "$AAR_DIR" ]; then
  mkdir -p "$AAR_DIR"
  for a in $(find "$GRADLE_HOME/caches/modules-2" -name '*.aar' 2>/dev/null); do
    d=$AAR_DIR/$(basename "$a" .aar); mkdir -p "$d"
    (cd "$d" && unzip -o -q "$a" classes.jar 2>/dev/null) || true
  done
fi
AARS=$(find "$AAR_DIR" -name 'classes.jar' | tr '\n' ':')

find core/src/main/java app/src/main/java -name '*.java' > "$OUT/sources.txt"
COUNT=$(wc -l < "$OUT/sources.txt")
[ "$COUNT" -gt 0 ] || fail "no sources found under core/src/main/java and app/src/main/java"

echo "Compiling $COUNT of the app's own source files against Android 7.0 (API 24)..."
"$JAVAC" -encoding UTF-8 -source 8 -target 8 -bootclasspath "$JAR" -proc:none -nowarn \
  -d "$OUT/classes" -cp "$R_JAR:$AARS:$DEPS" @"$OUT/sources.txt" > "$OUT/javac.txt" 2>&1
RC=$?

python3 - "$OUT/javac.txt" "$ALLOW" "$RC" <<'PY'
import re, sys
out, allow_path, rc = sys.argv[1], sys.argv[2], sys.argv[3]
lines = open(out, encoding='utf-8', errors='replace').read().split('\n')
blocks, cur = [], None
for line in lines:
    m = re.match(r'^(.*?\.java):(\d+): error: (.*)$', line)
    if m:
        cur = {'where': m.group(1).split('/')[-1] + ':' + m.group(2), 'msg': m.group(3), 'symbol': ''}
        blocks.append(cur)
    elif cur is not None and line.startswith('  symbol:'):
        cur['symbol'] = line.split(':', 1)[1].strip()
allowed = []
for line in open(allow_path, encoding='utf-8').read().split('\n'):
    line = line.strip()
    if not line or line.startswith('#'):
        continue
    key = line.partition('|')[0].strip()
    if not key or ':' not in key:
        continue
    f, _, sym = key.partition(':')
    allowed.append((f.strip(), sym.strip()))
def is_allowed(b):
    text = (b['symbol'] or '') + ' ' + b['msg']
    return any(f == b['where'].split(':')[0] and sym and sym in text for f, sym in allowed)
left = [b for b in blocks if not is_allowed(b)]
if not blocks and rc == '0':
    print("API 24 check passed: every one of the app's sources compiles against Android 7.0.")
    sys.exit(0)
if not left:
    print('API 24 check passed: %d compile error(s), all of them entries already listed in scripts/api24-allow.txt.' % len(blocks))
    sys.exit(0)
print('API 24 check FAILED: %d use(s) of something Android 7.0 does not have, not on the allowlist.' % len(left))
print()
for b in left:
    print('  %-30s %s' % (b['where'], b['symbol'] or b['msg']))
print()
print('Either use the Android-7-safe way, or put the call behind a Build.VERSION guard and add the')
print('symbol to scripts/api24-allow.txt with the reason and where the guard is.')
sys.exit(1)
PY
