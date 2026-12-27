#!/usr/bin/env bash
# Build HAAND CHAT v1.0 APK with a manual pipeline (no Gradle/AndroidX),
# same proven approach as PASHTO WALLET / Noorani AI Agent.
# Requires JDK 17 + Android SDK platforms/android-34 + build-tools/34.0.0
# (falls back to the shared ~/workspace/android-hesab/toolchain).
# Signing keystore lives in ./keystore/ (gitignored; never commit or ship it).
set -euo pipefail
ROOT="$(cd "$(dirname "$0")" && pwd)"
export JAVA_HOME="${JAVA_HOME:-$ROOT/toolchain/jdk}"
if [ ! -x "$JAVA_HOME/bin/javac" ]; then
  JAVA_HOME="$HOME/workspace/android-hesab/toolchain/jdk"
fi
export PATH="$JAVA_HOME/bin:$PATH"
ANDROID_HOME="${ANDROID_HOME:-$ROOT/toolchain/android-sdk}"
if [ ! -d "$ANDROID_HOME/build-tools" ]; then
  ANDROID_HOME="$HOME/workspace/android-hesab/toolchain/android-sdk"
fi
BT="$ANDROID_HOME/build-tools/34.0.0"
JAR="$ANDROID_HOME/platforms/android-34/android.jar"
BUILD="$ROOT/build"
OUT="${1:-$BUILD/HAAND-CHAT.apk}"

if [ ! -f "$ROOT/res/mipmap-xxxhdpi/ic_launcher.png" ]; then
  echo "== generating launcher icon =="
  python3 "$ROOT/tools/make_icon.py"
fi

rm -rf "$BUILD"
mkdir -p "$BUILD/gen" "$BUILD/classes" "$BUILD/dex" "$(dirname "$OUT")"

echo "== aapt2 compile/link =="
"$BT/aapt2" compile --dir "$ROOT/res" -o "$BUILD/res.zip"
"$BT/aapt2" link -o "$BUILD/unsigned.apk" -I "$JAR" \
  --manifest "$ROOT/AndroidManifest.xml" "$BUILD/res.zip" \
  -A "$ROOT/assets" \
  --java "$BUILD/gen"

echo "== javac =="
find "$ROOT/src" "$BUILD/gen" -name '*.java' > "$BUILD/sources.txt"
"$JAVA_HOME/bin/javac" -encoding UTF-8 -source 8 -target 8 \
  -cp "$JAR" -d "$BUILD/classes" @"$BUILD/sources.txt"

echo "== d8 =="
find "$BUILD/classes" -name '*.class' > "$BUILD/classes.txt"
"$BT/d8" --lib "$JAR" --min-api 24 --output "$BUILD/dex" @"$BUILD/classes.txt"
(cd "$BUILD/dex" && zip -q "$BUILD/unsigned.apk" classes.dex)

echo "== zipalign + sign =="
"$BT/zipalign" -f 4 "$BUILD/unsigned.apk" "$BUILD/aligned.apk"

KS_DIR="$ROOT/keystore"
KS="$KS_DIR/haand-chat.jks"
PASS_FILE="$KS_DIR/.pass"
mkdir -p "$KS_DIR"
if [ ! -f "$KS" ]; then
  if [ ! -f "$PASS_FILE" ]; then
    (openssl rand -base64 24 2>/dev/null || head -c 24 /dev/urandom | base64) > "$PASS_FILE"
    chmod 600 "$PASS_FILE"
  fi
  "$JAVA_HOME/bin/keytool" -genkeypair -keystore "$KS" -alias haandchat \
    -keyalg RSA -keysize 2048 -validity 10000 \
    -storepass "$(cat "$PASS_FILE")" -keypass "$(cat "$PASS_FILE")" \
    -dname "CN=HAAND CHAT, O=Noorani, C=AF"
  echo "Generated a new signing keystore at $KS (keep it safe for updates; never commit it)."
fi
"$BT/apksigner" sign --ks "$KS" --ks-key-alias haandchat \
  --ks-pass "pass:$(cat "$PASS_FILE")" --key-pass "pass:$(cat "$PASS_FILE")" \
  --v1-signing-enabled true --v2-signing-enabled true --v3-signing-enabled true \
  --min-sdk-version 21 \
  --out "$OUT" "$BUILD/aligned.apk"

echo "== verify =="
"$BT/apksigner" verify --verbose --min-sdk-version 21 "$OUT"
"$BT/zipalign" -c -v 4 "$OUT" | tail -1
"$BT/aapt2" dump permissions "$OUT" || true
"$BT/aapt2" dump badging "$OUT" | grep -E "^(package|sdkVersion|targetSdkVersion|application-label:|uses-permission)" || true
ls -l "$OUT"
sha256sum "$OUT"
echo "APK built: $OUT"
