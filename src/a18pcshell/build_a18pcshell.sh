#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REPO_ROOT="$(cd "$SCRIPT_DIR/../.." && pwd)"
BUILD_DIR="$SCRIPT_DIR/.build"
OUT_APK="$REPO_ROOT/prebuilt/apks/A18PcShell.apk"

SDK_BT="/opt/android-sdk/build-tools/35.0.0"
AAPT2="${AAPT2:-$SDK_BT/aapt2}"
D8="${D8:-$SDK_BT/d8}"
ZIPALIGN="${ZIPALIGN:-$SDK_BT/zipalign}"
APKSIGNER="${APKSIGNER:-$SDK_BT/apksigner}"
ANDROID_JAR="${ANDROID_JAR:-/opt/android-sdk/platforms/android-36/android.jar}"

rm -rf "$BUILD_DIR"
mkdir -p "$BUILD_DIR/gen" "$BUILD_DIR/classes" "$BUILD_DIR/dex" "$(dirname "$OUT_APK")"

# 1. Compile and link resources (produces R.java + base APK)
"$AAPT2" compile --dir "$SCRIPT_DIR/res" -o "$BUILD_DIR/res.zip"
"$AAPT2" link -I "$ANDROID_JAR" \
  --manifest "$SCRIPT_DIR/AndroidManifest.xml" \
  -A "$SCRIPT_DIR/assets" \
  --java "$BUILD_DIR/gen" \
  -o "$BUILD_DIR/base.apk" \
  "$BUILD_DIR/res.zip"

# 2. Compile Java sources (release 11 bytecode for d8 compatibility)
find "$SCRIPT_DIR/src" "$BUILD_DIR/gen" -name '*.java' > "$BUILD_DIR/sources.list"
javac --release 11 -cp "$ANDROID_JAR" -d "$BUILD_DIR/classes" @"$BUILD_DIR/sources.list"

# 3. Dex compiled classes with d8
find "$BUILD_DIR/classes" -name '*.class' > "$BUILD_DIR/classes.list"
"$D8" --lib "$ANDROID_JAR" --min-api 31 --output "$BUILD_DIR/dex" @"$BUILD_DIR/classes.list"

# 4. Pack classes.dex into APK
cp "$BUILD_DIR/base.apk" "$BUILD_DIR/unsigned.apk"
(cd "$BUILD_DIR/dex" && zip -q -u "$BUILD_DIR/unsigned.apk" classes.dex)

# 5. Zipalign and sign (reuse local keystore if available)
KEYSTORE="$REPO_ROOT/overlays/.build/overlay.jks"
if [ ! -f "$KEYSTORE" ]; then
  mkdir -p "$(dirname "$KEYSTORE")"
  keytool -genkeypair -v -keystore "$KEYSTORE" -storepass android -alias a18pc \
    -keypass android -keyalg RSA -keysize 2048 -validity 10000 \
    -dname "CN=A18PC, O=Android18PC, C=US" >/dev/null 2>&1
fi

"$ZIPALIGN" -f -p 4 "$BUILD_DIR/unsigned.apk" "$BUILD_DIR/aligned.apk"
"$APKSIGNER" sign --ks "$KEYSTORE" --ks-pass pass:android --key-pass pass:android \
  --ks-key-alias a18pc --out "$OUT_APK" "$BUILD_DIR/aligned.apk"
"$APKSIGNER" verify "$OUT_APK"

ls -lh "$OUT_APK"
echo "A18PCSHELL_BUILD_OK"
