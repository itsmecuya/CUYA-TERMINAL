#!/usr/bin/env bash
# Compiles the real upstream native libraries (libtermux.so, liblocal-socket.so) inside the
# isolated staging fork using NDK 29.0.14206865 ndk-build across all 4 upstream ABIs.
# NEVER creates fake .so files or fake bootstrap-*.zip archives.

set -euo pipefail

STAGING_DIR="${CUYA_STAGING_DIR:-/tmp/cuya-termux-fork-staging}"
NDK_DIR="${ANDROID_NDK_HOME:-${ANDROID_SDK_ROOT:-/opt/android/sdk}/ndk/29.0.14206865}"
OUT_DIR="${CUYA_NATIVE_OUT_DIR:-/tmp/cuya-native-build-out}"
ABIS="${CUYA_ABIS:-arm64-v8a armeabi-v7a x86_64 x86}"
BOOTSTRAP_DIR="${CUYA_BOOTSTRAP_DIR:-}"

if [ ! -x "$NDK_DIR/ndk-build" ]; then
  echo "ABORT: ndk-build not found at $NDK_DIR/ndk-build" >&2
  exit 1
fi

if [ ! -d "$STAGING_DIR" ]; then
  echo "ABORT: staging fork not found at $STAGING_DIR (run scripts/prepare_staging_fork.sh first)" >&2
  exit 1
fi

READELF="$(ls "$NDK_DIR"/toolchains/llvm/prebuilt/*/bin/llvm-readelf 2>/dev/null | head -n 1 || true)"
NM="$(ls "$NDK_DIR"/toolchains/llvm/prebuilt/*/bin/llvm-nm 2>/dev/null | head -n 1 || true)"

rm -rf "$OUT_DIR"
mkdir -p "$OUT_DIR/terminal-emulator" "$OUT_DIR/termux-shared"

echo "============================================================"
echo "CUYA TERMINAL MOD — Real NDK Native Library Compilation"
echo "============================================================"
echo "NDK     : $NDK_DIR"
echo "Staging : $STAGING_DIR"
echo "ABIs    : $ABIS"
echo "Output  : $OUT_DIR"
echo ""

echo "1) Building :terminal-emulator -> libtermux.so"
touch "$OUT_DIR/terminal-emulator-Application.mk"
"$NDK_DIR/ndk-build" -j"$(nproc)" \
  NDK_PROJECT_PATH="$STAGING_DIR/terminal-emulator/src/main" \
  APP_BUILD_SCRIPT="$STAGING_DIR/terminal-emulator/src/main/jni/Android.mk" \
  NDK_APPLICATION_MK="$OUT_DIR/terminal-emulator-Application.mk" \
  APP_ABI="$ABIS" \
  APP_PLATFORM="android-21" \
  APP_CFLAGS="-std=c11 -Wall -Wextra -Werror -Os -fno-stack-protector -Wl,--gc-sections" \
  NDK_OUT="$OUT_DIR/terminal-emulator/obj" \
  NDK_LIBS_OUT="$OUT_DIR/terminal-emulator/libs"

echo ""
echo "2) Building :termux-shared -> liblocal-socket.so"
"$NDK_DIR/ndk-build" -j"$(nproc)" \
  NDK_PROJECT_PATH="$STAGING_DIR/termux-shared/src/main" \
  APP_BUILD_SCRIPT="$STAGING_DIR/termux-shared/src/main/cpp/Android.mk" \
  NDK_APPLICATION_MK="$STAGING_DIR/termux-shared/src/main/cpp/Application.mk" \
  APP_ABI="$ABIS" \
  APP_PLATFORM="android-21" \
  NDK_OUT="$OUT_DIR/termux-shared/obj" \
  NDK_LIBS_OUT="$OUT_DIR/termux-shared/libs"

echo ""
echo "3) Checking :app -> libtermux-bootstrap.so"
if [ -n "$BOOTSTRAP_DIR" ] && [ -f "$BOOTSTRAP_DIR/bootstrap-aarch64.zip" ] && [ -f "$BOOTSTRAP_DIR/bootstrap-arm.zip" ] && [ -f "$BOOTSTRAP_DIR/bootstrap-i686.zip" ] && [ -f "$BOOTSTRAP_DIR/bootstrap-x86_64.zip" ]; then
  cp "$BOOTSTRAP_DIR"/bootstrap-*.zip "$STAGING_DIR/app/src/main/cpp/"
  "$NDK_DIR/ndk-build" -j"$(nproc)" \
    NDK_PROJECT_PATH="$STAGING_DIR/app/src/main" \
    APP_BUILD_SCRIPT="$STAGING_DIR/app/src/main/cpp/Android.mk" \
    APP_ABI="$ABIS" \
    APP_PLATFORM="android-21" \
    NDK_OUT="$OUT_DIR/app/obj" \
    NDK_LIBS_OUT="$OUT_DIR/app/libs"
else
  echo "  [SKIPPED] Custom bootstrap-{aarch64,arm,i686,x86_64}.zip not supplied."
  echo "            Honest status: libtermux-bootstrap.so NOT compiled (no fake bootstrap used)."
fi

echo ""
echo "=== ELF, LOAD Alignment & JNI Symbol Verification ==="
for so in $(find "$OUT_DIR" -path '*/libs/*' -name '*.so' | sort); do
  echo "--- $so ($(stat -c%s "$so") bytes) ---"
  "$READELF" -h "$so" | grep -E "Class:|Machine:" | tr -s ' '
  echo "  LOAD segment alignments:"
  "$READELF" -l "$so" | grep "LOAD" | awk '{print "   ", $1, "Align=" $NF}'
  echo "  Exported JNI symbols:"
  "$NM" -D --defined-only "$so" | grep "Java_com_termux" | awk '{print "   ", $3}'
done
echo ""
echo "Native compilation verification completed."
