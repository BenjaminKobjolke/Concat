#!/usr/bin/env bash
# One-time setup for building the Gradle Android app on Windows, inside WSL (Ubuntu).
# CI builds on Ubuntu (.github/workflows/mobile.yml); this mirrors its phone build.
#
# First, as root, in the Ubuntu terminal:
#   sudo apt-get update && sudo apt-get install -y build-essential cmake clang libclang-dev openjdk-17-jdk-headless
# Then, from the Windows checkout:
#   wsl -d Ubuntu -- bash /mnt/d/<path>/Concat/scripts/android-wsl/setup.sh
# Then build with build-apk.bat.
#
# Installs, all under $HOME: Rust (pinned toolchain) + cargo-ndk, the Android
# SDK/NDK, an LF clone of this checkout at ~/Concat (scripts in the Windows
# checkout have CRLF endings), and a local signing key.
# Safe to re-run: finished steps are skipped.
set -euo pipefail

win_repo=$(cd "$(dirname "$0")/../.." && pwd)
# `.*` after the closing quote drops the CR the Windows checkout's CRLF lines carry.
toolchain=$(sed -n 's/^channel = "\([^"]*\)".*/\1/p' "$win_repo/src/rust-toolchain.toml")
ndk_version=$(sed -n 's/.*ndkVersion = "\([^"]*\)".*/\1/p' "$win_repo/android-native/app/build.gradle.kts")

# Rust, the pinned toolchain, plus the phone target.
if [ ! -x ~/.cargo/bin/rustup ]; then
  curl -fsSL https://sh.rustup.rs | sh -s -- -y --default-toolchain none
fi
. ~/.cargo/env
rustup toolchain install "$toolchain" --profile minimal --target aarch64-linux-android
command -v cargo-ndk >/dev/null || cargo "+$toolchain" install cargo-ndk

# Linux Android SDK + NDK (the Windows SDK's NDK cannot run under Linux).
sdk=~/Android/Sdk
if [ ! -x "$sdk/cmdline-tools/latest/bin/sdkmanager" ]; then
  mkdir -p "$sdk/cmdline-tools"
  curl -fsSL -o /tmp/cmdtools.zip https://dl.google.com/android/repository/commandlinetools-linux-13114758_latest.zip
  unzip -q -o /tmp/cmdtools.zip -d "$sdk/cmdline-tools"
  mv "$sdk/cmdline-tools/cmdline-tools" "$sdk/cmdline-tools/latest"
fi
export JAVA_HOME=/usr/lib/jvm/java-17-openjdk-amd64
yes | "$sdk/cmdline-tools/latest/bin/sdkmanager" --licenses >/dev/null || true  # yes gets SIGPIPE under pipefail
"$sdk/cmdline-tools/latest/bin/sdkmanager" "platforms;android-35" "build-tools;35.0.0" "platform-tools" "ndk;$ndk_version"

# Ubuntu 20.04's cmake 3.16 is too old for NDK 28 (whisper.cpp); build-apk.sh puts ~/.local/bin first.
python3 -m pip install --user -q "cmake<4"

# LF clone on the Linux filesystem; build-apk.sh checks out the Windows checkout's snapshot in it.
[ -d ~/Concat ] || git clone "$win_repo" ~/Concat

# Signing key for release builds (local only, like CI's per-run key).
[ -f ~/concat-local.keystore ] || keytool -genkeypair -keystore ~/concat-local.keystore \
  -storepass concat -keypass concat -alias concat -keyalg RSA -keysize 2048 \
  -validity 10000 -dname "CN=Concat, O=Concat" >/dev/null

echo "Setup done. Build with scripts/android-wsl/build-apk.bat from Windows."
