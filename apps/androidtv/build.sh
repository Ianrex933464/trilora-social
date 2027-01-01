#!/usr/bin/env bash
# Build the TRILORA Android TV APK (Android 5.0 / API 21 and newer).
# The TV UI is the exact same HTML/CSS/JS app as the Samsung Orsay 2013 and
# Tizen editions (copied from smart-tv/samsung-2013 into assets/tv).
#
# Needs: JDK 8+ (17 works), Android SDK platform android-34, build-tools 34.0.0,
# and ffmpeg (to generate the TV banner and launcher icon).
# Usage: ANDROID_SDK_ROOT=/path/to/sdk JAVA_HOME=/path/to/jdk ./build.sh
set -euo pipefail

ROOT="$(cd "$(dirname "$0")" && pwd)"
REPO="$(cd "$ROOT/../.." && pwd)"
ANDROID_SDK_ROOT="${ANDROID_SDK_ROOT:-${ANDROID_HOME:-/tmp/android-sdk}}"
BUILD_TOOLS_VERSION="${BUILD_TOOLS_VERSION:-34.0.0}"
BUILD_TOOLS="$ANDROID_SDK_ROOT/build-tools/$BUILD_TOOLS_VERSION"
PLATFORM_JAR="$ANDROID_SDK_ROOT/platforms/android-34/android.jar"
VERSION_NAME="${VERSION_NAME:-1.1.0}"
VERSION_CODE="${VERSION_CODE:-2}"

if [ -z "${JAVA_HOME:-}" ] && [ -x /tmp/tools/jdk/bin/javac ]; then JAVA_HOME=/tmp/tools/jdk; fi
if [ -n "${JAVA_HOME:-}" ] && [ -x "$JAVA_HOME/bin/javac" ]; then
  JAVAC="$JAVA_HOME/bin/javac"; JAR="$JAVA_HOME/bin/jar"; KEYTOOL="$JAVA_HOME/bin/keytool"
else
  JAVAC="$(command -v javac)"; JAR="$(command -v jar)"; KEYTOOL="$(command -v keytool)"
  JAVA_HOME="$(cd "$(dirname "$JAVAC")/.." && pwd)"
fi
export JAVA_HOME
export PATH="$JAVA_HOME/bin:$PATH"

for f in "$BUILD_TOOLS/aapt2" "$BUILD_TOOLS/d8" "$BUILD_TOOLS/zipalign" "$BUILD_TOOLS/apksigner" "$PLATFORM_JAR"; do
  if [ ! -e "$f" ]; then echo "Missing build dependency: $f" >&2; exit 1; fi
done

SHARED="$REPO/smart-tv/samsung-2013"
TV="$ROOT/assets/tv"
rm -rf "$TV"
mkdir -p "$TV/js" "$TV/css" "$TV/images"
cp "$SHARED/index.html" "$TV/"
cp "$SHARED"/css/* "$TV/css/"
cp "$SHARED"/js/* "$TV/js/"
cp "$SHARED"/images/* "$TV/images/"
printf "window.TRILORA_PLATFORM = 'androidtv';\n" > "$TV/js/platform.js"

# Android TV banner (320x180) and launcher icon (256x256).
mkdir -p "$ROOT/res/drawable"
if command -v ffmpeg >/dev/null 2>&1; then
  ffmpeg -y -loglevel error -f lavfi -i "color=c=0x0b2b40:s=320x180" -i "$SHARED/images/logo.png" \
    -filter_complex "[1:v]scale=290:150:force_original_aspect_ratio=decrease[l];[0:v][l]overlay=(W-w)/2:(H-h)/2" \
    -frames:v 1 "$ROOT/res/drawable/app_banner.png"
  ffmpeg -y -loglevel error -f lavfi -i "color=c=0x0b2b40:s=256x256" -i "$SHARED/images/logo.png" \
    -filter_complex "[1:v]scale=236:236:force_original_aspect_ratio=decrease[l];[0:v][l]overlay=(W-w)/2:(H-h)/2" \
    -frames:v 1 "$ROOT/res/drawable/ic_launcher.png"
fi
if [ ! -f "$ROOT/res/drawable/app_banner.png" ] || [ ! -f "$ROOT/res/drawable/ic_launcher.png" ]; then
  echo "ffmpeg is required to generate the Android TV banner and icon." >&2
  exit 1
fi

BUILD="$ROOT/build"
OUT_DIR="$REPO/dist/androidtv"
OUT="$OUT_DIR/trilora-androidtv-$VERSION_NAME.apk"
KEYSTORE="${TRILORA_ANDROID_KEYSTORE:-$HOME/.trilora-android-release.keystore}"
KEY_ALIAS="${TRILORA_KEY_ALIAS:-trilora}"
KS_PASS="${TRILORA_KEYSTORE_PASS:-trilora-dev-pass}"

rm -rf "$BUILD"
mkdir -p "$BUILD/classes" "$BUILD/dex" "$BUILD/gen" "$OUT_DIR"

echo "[1/7] Compiling resources"
"$BUILD_TOOLS/aapt2" compile --dir "$ROOT/res" -o "$BUILD/res.zip"

echo "[2/7] Linking resources, manifest and assets"
"$BUILD_TOOLS/aapt2" link -o "$BUILD/base.apk" -I "$PLATFORM_JAR" \
  --manifest "$ROOT/AndroidManifest.xml" -R "$BUILD/res.zip" -A "$ROOT/assets" \
  --java "$BUILD/gen" --min-sdk-version 21 --target-sdk-version 34 \
  --version-code "$VERSION_CODE" --version-name "$VERSION_NAME" --auto-add-overlay

echo "[3/7] Compiling Java sources"
find "$ROOT/src" "$BUILD/gen" -name '*.java' > "$BUILD/sources.txt"
"$JAVAC" -source 8 -target 8 -encoding UTF-8 -bootclasspath "$PLATFORM_JAR" -classpath "$PLATFORM_JAR" \
  -d "$BUILD/classes" @"$BUILD/sources.txt"
"$JAR" cf "$BUILD/classes.jar" -C "$BUILD/classes" .

echo "[4/7] Converting bytecode to dex"
"$BUILD_TOOLS/d8" --release --min-api 21 --lib "$PLATFORM_JAR" --output "$BUILD/dex" "$BUILD/classes.jar"
( cd "$BUILD" && zip -q -j base.apk dex/classes.dex )

echo "[5/7] Aligning APK"
"$BUILD_TOOLS/zipalign" -f -p 4 "$BUILD/base.apk" "$BUILD/aligned.apk"

echo "[6/7] Signing APK"
if [ ! -f "$KEYSTORE" ]; then
  "$KEYTOOL" -genkeypair -keystore "$KEYSTORE" -alias "$KEY_ALIAS" -keyalg RSA -keysize 2048 \
    -validity 10000 -storepass "$KS_PASS" -keypass "$KS_PASS" \
    -dname "CN=TRILORA, OU=TV, O=TRILORA, L=Bucharest, C=RO" >/dev/null 2>&1
fi
"$BUILD_TOOLS/apksigner" sign --ks "$KEYSTORE" --ks-key-alias "$KEY_ALIAS" \
  --ks-pass "pass:$KS_PASS" --key-pass "pass:$KS_PASS" --out "$OUT" "$BUILD/aligned.apk"

echo "[7/7] Verifying APK"
"$BUILD_TOOLS/apksigner" verify --verbose "$OUT" > "$BUILD/verify.txt"
"$BUILD_TOOLS/aapt2" dump badging "$OUT" > "$BUILD/badging.txt"
grep -E "^(package|sdkVersion|targetSdkVersion|application-label|launchable-activity|uses-feature)" "$BUILD/badging.txt" || true
grep -E "Verifies|Verified using" "$BUILD/verify.txt" || true
unzip -l "$OUT" | grep -E "assets/tv/(index.html|config.xml)|assets/tv/js/app.js" || true

if [ -d "$REPO/public/downloads" ]; then cp "$OUT" "$REPO/public/downloads/trilora-androidtv-$VERSION_NAME.apk"; fi
echo "APK: $OUT"
echo "Size: $(wc -c < "$OUT") bytes"
echo "SHA-256: $(sha256sum "$OUT" | awk '{print $1}')"
