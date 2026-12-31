#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
OUT_DIR="$SCRIPT_DIR/out"
WORK_DIR="$SCRIPT_DIR/.build"

AAPT2="${AAPT2:-/opt/android-sdk/build-tools/35.0.0/aapt2}"
ZIPALIGN="${ZIPALIGN:-/opt/android-sdk/build-tools/35.0.0/zipalign}"
APKSIGNER="${APKSIGNER:-/opt/android-sdk/build-tools/35.0.0/apksigner}"
ANDROID_JAR="${ANDROID_JAR:-/opt/android-sdk/platforms/android-36/android.jar}"

mkdir -p "$OUT_DIR" "$WORK_DIR"

KEYSTORE="$WORK_DIR/overlay.jks"
if [ ! -f "$KEYSTORE" ]; then
  keytool -genkeypair -v -keystore "$KEYSTORE" -storepass android -alias a18pc \
    -keypass android -keyalg RSA -keysize 2048 -validity 10000 \
    -dname "CN=A18PC, O=Android18PC, C=US" >/dev/null 2>&1
fi

build_rro() {
  local name="$1"
  local dir="$SCRIPT_DIR/$name"
  "$AAPT2" compile --dir "$dir/res" -o "$WORK_DIR/${name}_res.zip"
  "$AAPT2" link -I "$ANDROID_JAR" \
    --manifest "$dir/AndroidManifest.xml" \
    -o "$WORK_DIR/${name}_unsigned.apk" \
    "$WORK_DIR/${name}_res.zip"
  "$ZIPALIGN" -f -p 4 "$WORK_DIR/${name}_unsigned.apk" "$WORK_DIR/${name}_aligned.apk"
  "$APKSIGNER" sign --ks "$KEYSTORE" --ks-pass pass:android --key-pass pass:android \
    --ks-key-alias a18pc --out "$OUT_DIR/${name}.apk" "$WORK_DIR/${name}_aligned.apk"
  "$APKSIGNER" verify "$OUT_DIR/${name}.apk"
  echo "Built $OUT_DIR/${name}.apk"
}

build_rro "A18PcFrameworkOverlay"
build_rro "A18PcSystemUIOverlay"
build_rro "A18PcLauncherOverlay"
build_rro "A18PcSettingsOverlay"
build_rro "A18PcSettingsProviderOverlay"
build_rro "A18PcCustomBarsFrameworkOverlay"
build_rro "A18PcCustomBarsSystemUIOverlay"
