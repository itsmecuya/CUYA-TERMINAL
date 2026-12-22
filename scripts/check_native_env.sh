#!/usr/bin/env bash
# Read-only environment verification for building the native CUYA Terminal Mod (Termux fork).
# Never fabricates outputs or downloads binaries. Exits non-zero if required native tools are missing.

set -uo pipefail

REQUIRED_SHA="e61a5bec9cb0a4b69476c35d08381a3ab94c6c4d"
REQUIRED_NDK_VERSION="29.0.14206865"
REQUIRED_COMPILE_SDK="android-36"
UPSTREAM_DIR="${TERMUX_UPSTREAM_DIR:-/tmp/termux-app-upstream}"

FAIL=0
WARN=0

pass() { printf "  [PASS] %s\n" "$1"; }
warn() { printf "  [WARN] %s\n" "$1"; WARN=$((WARN + 1)); }
fail() { printf "  [FAIL] %s\n" "$1"; FAIL=$((FAIL + 1)); }

echo "============================================================"
echo "CUYA TERMINAL MOD — Native Build Environment Audit"
echo "============================================================"
echo "Required upstream SHA : $REQUIRED_SHA"
echo "Required NDK version  : $REQUIRED_NDK_VERSION"
echo "Required compile SDK  : $REQUIRED_COMPILE_SDK"
echo "Upstream directory    : $UPSTREAM_DIR"
echo ""

echo "1) Core CLI & JDK"
if command -v git >/dev/null 2>&1; then
  pass "git available: $(git --version)"
else
  fail "git not found in PATH"
fi

if command -v java >/dev/null 2>&1; then
  JAVA_VER="$(java -version 2>&1 | head -n 1)"
  pass "java available: $JAVA_VER"
else
  fail "java not found in PATH"
fi

if command -v curl >/dev/null 2>&1; then
  pass "curl available: $(curl --version | head -n 1)"
else
  warn "curl not found (needed for manual bootstrap SHA-256 verification)"
fi

if command -v sha256sum >/dev/null 2>&1; then
  pass "sha256sum available"
else
  warn "sha256sum not found"
fi

echo ""
echo "2) Android SDK"
SDK_ROOT="${ANDROID_SDK_ROOT:-${ANDROID_HOME:-}}"
if [ -n "$SDK_ROOT" ] && [ -d "$SDK_ROOT" ]; then
  pass "Android SDK root: $SDK_ROOT"
  if [ -d "$SDK_ROOT/platforms/$REQUIRED_COMPILE_SDK" ]; then
    pass "Platform $REQUIRED_COMPILE_SDK installed"
  else
    fail "Platform $REQUIRED_COMPILE_SDK missing in $SDK_ROOT/platforms/"
  fi
  if [ -d "$SDK_ROOT/platforms/android-37.0" ] || [ -d "$SDK_ROOT/platforms/android-37" ]; then
    pass "Workspace platform android-37 present"
  else
    warn "Workspace platform android-37 not found"
  fi
else
  fail "ANDROID_SDK_ROOT / ANDROID_HOME not set or directory missing"
fi

echo ""
echo "3) Android NDK & Native Toolchain"
NDK_DIR=""
if [ -n "${ANDROID_NDK_HOME:-}" ] && [ -d "$ANDROID_NDK_HOME" ]; then
  NDK_DIR="$ANDROID_NDK_HOME"
elif [ -n "$SDK_ROOT" ] && [ -d "$SDK_ROOT/ndk/$REQUIRED_NDK_VERSION" ]; then
  NDK_DIR="$SDK_ROOT/ndk/$REQUIRED_NDK_VERSION"
fi

if [ -n "$NDK_DIR" ]; then
  pass "NDK directory found: $NDK_DIR"
  if [ -f "$NDK_DIR/source.properties" ]; then
    ACTUAL_REV="$(grep -E '^Pkg\.Revision' "$NDK_DIR/source.properties" | cut -d= -f2 | tr -d '[:space:]')"
    if [ "$ACTUAL_REV" = "$REQUIRED_NDK_VERSION" ]; then
      pass "NDK revision matches required $REQUIRED_NDK_VERSION"
    else
      warn "NDK revision is '$ACTUAL_REV', expected '$REQUIRED_NDK_VERSION'"
    fi
  fi
  if [ -x "$NDK_DIR/ndk-build" ]; then
    pass "ndk-build executable found"
  else
    fail "ndk-build missing in $NDK_DIR"
  fi
  CLANG_BIN="$(ls "$NDK_DIR"/toolchains/llvm/prebuilt/*/bin/clang 2>/dev/null | head -n 1 || true)"
  if [ -n "$CLANG_BIN" ] && [ -x "$CLANG_BIN" ]; then
    pass "NDK clang found: $CLANG_BIN"
  else
    fail "NDK clang compiler not found under $NDK_DIR/toolchains/llvm/prebuilt"
  fi
else
  fail "Android NDK $REQUIRED_NDK_VERSION is NOT installed (ANDROID_NDK_HOME unset and \$SDK_ROOT/ndk/$REQUIRED_NDK_VERSION missing)"
fi

if command -v cmake >/dev/null 2>&1; then
  pass "cmake available: $(cmake --version | head -n 1)"
else
  warn "cmake not found (optional; upstream termux-app uses ndk-build/Android.mk, not CMake)"
fi

echo ""
echo "4) Upstream termux-app Reference Clone"
if [ -d "$UPSTREAM_DIR/.git" ]; then
  ACTUAL_SHA="$(git -C "$UPSTREAM_DIR" rev-parse HEAD 2>/dev/null || echo 'ERROR')"
  if [ "$ACTUAL_SHA" = "$REQUIRED_SHA" ]; then
    pass "Upstream HEAD matches pinned SHA: $ACTUAL_SHA"
  else
    fail "Upstream HEAD mismatch! Expected $REQUIRED_SHA, got $ACTUAL_SHA"
  fi
else
  warn "Upstream clone not found at $UPSTREAM_DIR (clone https://github.com/termux/termux-app.git and checkout $REQUIRED_SHA)"
fi

echo ""
echo "5) Native Build Targets (Upstream Audit Verification)"
if [ -d "$UPSTREAM_DIR" ]; then
  for mk in \
    "terminal-emulator/src/main/jni/Android.mk" \
    "termux-shared/src/main/cpp/Android.mk" \
    "app/src/main/cpp/Android.mk"; do
    if [ -f "$UPSTREAM_DIR/$mk" ]; then
      pass "Found $mk"
    else
      fail "Missing $mk"
    fi
  done
else
  warn "Skipping Android.mk check (no upstream clone at $UPSTREAM_DIR)"
fi

echo ""
echo "============================================================"
printf "Summary: %d failure(s), %d warning(s)\n" "$FAIL" "$WARN"
if [ "$FAIL" -gt 0 ]; then
  echo "RESULT: NOT READY for native termux-app fork compilation."
  echo "Install NDK $REQUIRED_NDK_VERSION and platform $REQUIRED_COMPILE_SDK locally, then re-run."
  exit 1
else
  echo "RESULT: Ready for local native compilation check."
  exit 0
fi
