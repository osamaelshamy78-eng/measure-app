#!/usr/bin/env bash
# Installs the Android SDK pieces this project needs into $ANDROID_SDK_ROOT
# (default ~/android-sdk) and writes local.properties. Safe to run again.
set -euo pipefail
SDK="${ANDROID_SDK_ROOT:-$HOME/android-sdk}"
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
TOOLS_ZIP="commandlinetools-linux-13114758_latest.zip"
if [ ! -x "$SDK/cmdline-tools/latest/bin/sdkmanager" ]; then
  mkdir -p "$SDK/cmdline-tools"
  tmp="$(mktemp -d)"
  curl -fsSL "https://dl.google.com/android/repository/$TOOLS_ZIP" -o "$tmp/tools.zip"
  unzip -q "$tmp/tools.zip" -d "$tmp"
  rm -rf "$SDK/cmdline-tools/latest"
  mv "$tmp/cmdline-tools" "$SDK/cmdline-tools/latest"
  rm -rf "$tmp"
fi
SM="$SDK/cmdline-tools/latest/bin/sdkmanager"
if [ ! -d "$SDK/platforms/android-36" ] || [ ! -d "$SDK/build-tools/36.0.0" ]; then
  yes | "$SM" --sdk_root="$SDK" --licenses >/dev/null || true
  "$SM" --sdk_root="$SDK" "platform-tools" "platforms;android-36" "build-tools;36.0.0" >/dev/null
fi
echo "sdk.dir=$SDK" > "$ROOT/local.properties"
echo "Android SDK ready at $SDK"
