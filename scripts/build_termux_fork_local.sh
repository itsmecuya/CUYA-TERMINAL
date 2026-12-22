#!/usr/bin/env bash
# Safe local build orchestrator for the CUYA TERMINAL MOD native Termux fork.
# Strictly read-only with respect to git remotes (never commits, pushes, or creates releases).
# Refuses to fabricate native artifacts or proceed without a valid NDK + pinned upstream SHA.

set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REQUIRED_SHA="e61a5bec9cb0a4b69476c35d08381a3ab94c6c4d"
UPSTREAM_DIR="${TERMUX_UPSTREAM_DIR:-/tmp/termux-app-upstream}"
PREFIX_MODE="${CUYA_PREFIX_MODE:-custom}" # "original" or "custom"
APP_ID="${CUYA_APPLICATION_ID:-com.cuya.terminal}"
BOOTSTRAP_DIR="${CUYA_BOOTSTRAP_DIR:-}"
DRY_RUN="${DRY_RUN:-1}"

usage() {
  cat <<EOF
Usage: $(basename "$0") [--execute] [--upstream-dir PATH] [--prefix-mode original|custom] [--app-id ID] [--bootstrap-dir PATH]

Options:
  --execute            Run Gradle native build commands (default is dry-run verification only).
  --upstream-dir PATH  Path to termux-app clone checked out at $REQUIRED_SHA.
  --prefix-mode MODE   'original' (com.termux + official bootstrap) or 'custom' (custom prefix + custom bootstrap).
  --app-id ID          Application ID for custom mode (default: com.cuya.terminal).
  --bootstrap-dir PATH Directory containing custom bootstrap-*.zip archives (required when --prefix-mode custom --execute).
EOF
}

while [ $# -gt 0 ]; do
  case "$1" in
    --execute) DRY_RUN=0; shift ;;
    --upstream-dir) UPSTREAM_DIR="$2"; shift 2 ;;
    --prefix-mode) PREFIX_MODE="$2"; shift 2 ;;
    --app-id) APP_ID="$2"; shift 2 ;;
    --bootstrap-dir) BOOTSTRAP_DIR="$2"; shift 2 ;;
    -h|--help) usage; exit 0 ;;
    *) echo "Unknown argument: $1" >&2; usage; exit 2 ;;
  esac
done

echo "=== CUYA Native Fork Local Build Wrapper ==="
echo "Upstream dir : $UPSTREAM_DIR"
echo "Prefix mode  : $PREFIX_MODE"
echo "App ID       : $([ "$PREFIX_MODE" = "original" ] && echo "com.termux" || echo "$APP_ID")"
echo "Mode         : $([ "$DRY_RUN" = "1" ] && echo "DRY-RUN (no build executed)" || echo "EXECUTE")"
echo ""

TERMUX_UPSTREAM_DIR="$UPSTREAM_DIR" "$SCRIPT_DIR/check_native_env.sh"

# Re-verify pinned SHA defensively
ACTUAL_SHA="$(git -C "$UPSTREAM_DIR" rev-parse HEAD)"
if [ "$ACTUAL_SHA" != "$REQUIRED_SHA" ]; then
  echo "ABORT: upstream SHA mismatch ($ACTUAL_SHA != $REQUIRED_SHA)" >&2
  exit 1
fi

if [ "$PREFIX_MODE" = "custom" ]; then
  if [ "$APP_ID" = "com.termux" ]; then
    echo "ABORT: --prefix-mode custom cannot use com.termux" >&2
    exit 1
  fi
  PREFIX_PATH="/data/data/${APP_ID}/files/usr"
  SHEBANG_LEN=$(( ${#PREFIX_PATH} + 18 )) # "#!<prefix>/bin/env python3"
  echo "Custom prefix path : $PREFIX_PATH"
  echo "Sample shebang len : $SHEBANG_LEN / 128 bytes"
  if [ "$SHEBANG_LEN" -ge 128 ]; then
    echo "ABORT: custom prefix exceeds Linux BINPRM_BUF_SIZE (128 bytes)" >&2
    exit 1
  fi
  if [ -z "$BOOTSTRAP_DIR" ]; then
    echo "ABORT: custom prefix mode requires --bootstrap-dir containing custom-built bootstrap-{aarch64,arm,i686,x86_64}.zip from termux-packages." >&2
    echo "       Official Termux bootstrap zips hardcode /data/data/com.termux/files/usr and MUST NOT be used for custom prefixes." >&2
    exit 1
  fi
  for arch in aarch64 arm i686 x86_64; do
    if [ ! -f "$BOOTSTRAP_DIR/bootstrap-${arch}.zip" ]; then
      echo "ABORT: missing $BOOTSTRAP_DIR/bootstrap-${arch}.zip" >&2
      exit 1
    fi
  done
  echo "Custom bootstrap archives verified present."
elif [ "$PREFIX_MODE" = "original" ]; then
  echo "Using upstream com.termux prefix; official apt-android-7 bootstraps (SHA-256 verified) apply."
else
  echo "ABORT: invalid --prefix-mode '$PREFIX_MODE' (expected 'original' or 'custom')" >&2
  exit 2
fi

if [ "$DRY_RUN" = "1" ]; then
  echo ""
  echo "Dry-run complete. No Gradle build or signing was executed."
  echo "Planned local command sequence in '$UPSTREAM_DIR':"
  if [ "$PREFIX_MODE" = "original" ]; then
    echo "  ./gradlew :app:downloadBootstraps"
  else
    echo "  # Copy verified custom bootstrap-*.zip into $UPSTREAM_DIR/app/src/main/cpp/"
  fi
  echo "  ./gradlew :terminal-emulator:compileDebugJavaWithJavac :termux-shared:compileDebugJavaWithJavac :app:compileDebugJavaWithJavac"
  echo "  # NOTE: No release APK signing is run by this script."
  exit 0
fi

echo ""
echo "Executing local compile check inside $UPSTREAM_DIR (no release signing)..."
if [ "$PREFIX_MODE" = "original" ]; then
  (cd "$UPSTREAM_DIR" && ./gradlew :app:downloadBootstraps)
else
  cp "$BOOTSTRAP_DIR"/bootstrap-*.zip "$UPSTREAM_DIR/app/src/main/cpp/"
fi

# Compile-only verification without signing or publishing
(cd "$UPSTREAM_DIR" && ./gradlew :terminal-emulator:compileDebugJavaWithJavac :termux-shared:compileDebugJavaWithJavac :app:compileDebugJavaWithJavac)
echo "Local compile check finished."
