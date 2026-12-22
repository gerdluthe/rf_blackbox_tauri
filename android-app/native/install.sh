#!/usr/bin/env bash
# Baut das Heli-USB-Modul in das von "npx cap add android" erzeugte Projekt ein (laeuft im GitHub-Workflow).
set -euo pipefail
cd "$(dirname "$0")/.."
APP=android/app
PKG=$APP/src/main/java/de/gerd/rfloganalyzer
mkdir -p "$PKG" "$APP/src/main/cpp"
cp native/java/HeliUsbPlugin.java native/java/MainActivity.java "$PKG/"
cp native/cpp/heliusb.c native/cpp/CMakeLists.txt "$APP/src/main/cpp/"
NDKV=""
if [ -n "${ANDROID_NDK_LATEST_HOME:-}" ]; then NDKV="$(basename "$ANDROID_NDK_LATEST_HOME")"; fi
{
  echo ""
  echo "android {"
  [ -n "$NDKV" ] && echo "    ndkVersion \"$NDKV\""
  echo "    externalNativeBuild { cmake { path \"src/main/cpp/CMakeLists.txt\" } }"
  echo "}"
} >> "$APP/build.gradle"
# USB-Host als optionale Funktion melden
MF=$APP/src/main/AndroidManifest.xml
grep -q 'android.hardware.usb.host' "$MF" || sed -i 's#<application#<uses-feature android:name="android.hardware.usb.host" android:required="false" />\n    <application#' "$MF"
echo "Heli-USB-Modul eingebaut (NDK: ${NDKV:-Standard})"
