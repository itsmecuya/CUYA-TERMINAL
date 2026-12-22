#!/usr/bin/env bash
# Deterministic 11-step orchestrator for the CUYA TERMINAL MOD native bootstrap & staging APK pipeline.
# SAFE BY DESIGN:
#   - set -Eeuo pipefail with ERR trap
#   - NEVER touches /app or GitHub remotes
#   - NEVER deletes existing staging folders or user artifacts
#   - NEVER uses sudo, NEVER stores credentials, NEVER creates fake archives or .so files
#   - Supports --check-only for safe preflight verification without running builds

set -Eeuo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REPO_ROOT="$(cd "$SCRIPT_DIR/.." && pwd)"

REQUIRED_APP_SHA="e61a5bec9cb0a4b69476c35d08381a3ab94c6c4d"
REQUIRED_PKGS_SHA="586fee136a51a87e0fdd434924c594848635b35b"
REQUIRED_NDK_VERSION="29.0.14206865"
TARGET_APP_ID="com.cuya.terminal"
TARGET_PREFIX="/data/data/${TARGET_APP_ID}/files/usr"
TARGET_ARCHES=("aarch64" "arm" "i686" "x86_64")

CHECK_ONLY=0
ALLOW_UNPINNED=0
UPSTREAM_APP_DIR="${TERMUX_UPSTREAM_DIR:-/tmp/termux-app-upstream}"
PACKAGES_DIR="${TERMUX_PACKAGES_DIR:-/tmp/termux-packages-audit}"
STAGING_DIR="${CUYA_STAGING_DIR:-/tmp/cuya-termux-fork-staging}"
LOG_DIR="${CUYA_PIPELINE_LOG_DIR:-/tmp/cuya-native-pipeline-logs}"

usage() {
  cat <<EOF
Usage: $(basename "$0") [OPTIONS]

Options:
  --check-only            Verify prerequisites and pinned commits only (no build executed).
  --packages-dir PATH     Path to full termux-packages git clone (default: $PACKAGES_DIR).
  --upstream-dir PATH     Path to termux-app git clone (default: $UPSTREAM_APP_DIR).
  --staging-dir PATH      Path to existing or target staging fork (default: $STAGING_DIR).
  --log-dir PATH          Directory for timestamped build logs & manifest (default: $LOG_DIR).
  --allow-unpinned        Warn instead of aborting on termux-packages SHA mismatch.
  -h, --help              Show this help.
EOF
}

while [ $# -gt 0 ]; do
  case "$1" in
    --check-only) CHECK_ONLY=1; shift ;;
    --packages-dir) PACKAGES_DIR="$2"; shift 2 ;;
    --upstream-dir) UPSTREAM_APP_DIR="$2"; shift 2 ;;
    --staging-dir) STAGING_DIR="$2"; shift 2 ;;
    --log-dir) LOG_DIR="$2"; shift 2 ;;
    --allow-unpinned) ALLOW_UNPINNED=1; shift ;;
    -h|--help) usage; exit 0 ;;
    *) echo "ERROR: Unknown argument: $1" >&2; usage; exit 2 ;;
  esac
done

mkdir -p "$LOG_DIR"
STAMP="$(date -u +%Y%m%dT%H%M%SZ)"
LOG_FILE="$LOG_DIR/pipeline-${STAMP}.log"
MANIFEST_FILE="$LOG_DIR/artifact-manifest-${STAMP}.txt"

exec > >(tee -a "$LOG_FILE") 2>&1
trap 'echo "[ABORT] Pipeline failed at line $LINENO (exit=$?). Log: $LOG_FILE" >&2' ERR

step() { printf "\n[%02d/11] %s\n" "$1" "$2"; }

echo "============================================================"
echo "CUYA TERMINAL MOD — Deterministic Native Pipeline"
echo "============================================================"
echo "Mode          : $([ "$CHECK_ONLY" -eq 1 ] && echo "CHECK-ONLY (no build)" || echo "FULL EXECUTION")"
echo "Target appId  : $TARGET_APP_ID"
echo "Target prefix : $TARGET_PREFIX"
echo "Required NDK  : $REQUIRED_NDK_VERSION"
echo "App SHA pin   : $REQUIRED_APP_SHA"
echo "Pkgs SHA pin  : $REQUIRED_PKGS_SHA"
echo "Packages dir  : $PACKAGES_DIR"
echo "Staging dir   : $STAGING_DIR"
echo "Log file      : $LOG_FILE"

BLOCKERS=0

# Step 1: Host prerequisites & container engine
step 1 "Checking host prerequisites and Docker/Podman availability"
CONTAINER_ENGINE=""
if command -v docker >/dev/null 2>&1; then
  if docker info >/dev/null 2>&1; then
    CONTAINER_ENGINE="docker"
    echo "  [PASS] docker available and daemon reachable"
  else
    echo "  [FAIL] docker binary found, but daemon is not reachable"
    BLOCKERS=$((BLOCKERS + 1))
  fi
elif command -v podman >/dev/null 2>&1; then
  CONTAINER_ENGINE="podman"
  echo "  [PASS] podman available"
else
  echo "  [BLOCKED] Neither docker nor podman is installed on this host"
  BLOCKERS=$((BLOCKERS + 1))
fi

SDK_ROOT="${ANDROID_SDK_ROOT:-${ANDROID_HOME:-/opt/android/sdk}}"
NDK_DIR="${ANDROID_NDK_HOME:-$SDK_ROOT/ndk/$REQUIRED_NDK_VERSION}"
if [ -x "$NDK_DIR/ndk-build" ]; then
  echo "  [PASS] NDK $REQUIRED_NDK_VERSION found at $NDK_DIR"
else
  echo "  [BLOCKED] NDK $REQUIRED_NDK_VERSION missing at $NDK_DIR"
  BLOCKERS=$((BLOCKERS + 1))
fi

# Step 2: Check pinned upstream commits
step 2 "Verifying pinned upstream commits"
if [ -d "$UPSTREAM_APP_DIR/.git" ]; then
  ACTUAL_APP_SHA="$(git -C "$UPSTREAM_APP_DIR" rev-parse HEAD)"
  if [ "$ACTUAL_APP_SHA" = "$REQUIRED_APP_SHA" ]; then
    echo "  [PASS] termux-app HEAD matches $REQUIRED_APP_SHA"
  else
    echo "  [FAIL] termux-app SHA mismatch: got $ACTUAL_APP_SHA"
    exit 1
  fi
else
  echo "  [BLOCKED] termux-app clone missing at $UPSTREAM_APP_DIR"
  BLOCKERS=$((BLOCKERS + 1))
fi

if [ -d "$PACKAGES_DIR/.git" ]; then
  ACTUAL_PKGS_SHA="$(git -C "$PACKAGES_DIR" rev-parse HEAD)"
  if [ "$ACTUAL_PKGS_SHA" = "$REQUIRED_PKGS_SHA" ]; then
    echo "  [PASS] termux-packages HEAD matches $REQUIRED_PKGS_SHA"
  elif [ "$ALLOW_UNPINNED" -eq 1 ]; then
    echo "  [WARN] termux-packages SHA mismatch ($ACTUAL_PKGS_SHA != $REQUIRED_PKGS_SHA), continuing (--allow-unpinned)"
  else
    echo "  [FAIL] termux-packages SHA mismatch: got $ACTUAL_PKGS_SHA (expected $REQUIRED_PKGS_SHA)"
    exit 1
  fi
else
  echo "  [BLOCKED] termux-packages clone missing at $PACKAGES_DIR"
  BLOCKERS=$((BLOCKERS + 1))
fi

if [ "$CHECK_ONLY" -eq 1 ]; then
  echo ""
  echo "CHECK-ONLY finished. Blockers detected: $BLOCKERS"
  echo "Log saved to: $LOG_FILE"
  if [ "$BLOCKERS" -gt 0 ]; then
    exit 3
  fi
  exit 0
fi

if [ "$BLOCKERS" -gt 0 ]; then
  echo ""
  echo "ABORT: Cannot execute full pipeline with $BLOCKERS blocker(s)." >&2
  echo "       Run on a Linux host/CI with Docker, NDK $REQUIRED_NDK_VERSION, and both pinned clones." >&2
  exit 3
fi

# Step 3: Verify full termux-packages environment (not sparse checkout)
step 3 "Preparing termux-packages custom-prefix environment"
if [ ! -x "$PACKAGES_DIR/scripts/build-bootstraps.sh" ] || [ ! -x "$PACKAGES_DIR/build-package.sh" ]; then
  echo "ABORT: $PACKAGES_DIR does not appear to be a full termux-packages checkout." >&2
  exit 1
fi
# shellcheck source=/dev/null
source "$REPO_ROOT/staging/apt-repo-template/termux-packages-env.sh"

# Step 4: Build all 4 custom bootstrap ABIs
step 4 "Building 4 custom bootstrap ABIs via $CONTAINER_ENGINE"
"$REPO_ROOT/staging/docker/run-custom-bootstrap.sh" "$PACKAGES_DIR" "${TARGET_ARCHES[*]}"

# Step 5: Collect 4 ZIPs from official upstream output path (repo root)
step 5 "Collecting 4 bootstrap archives from upstream output path"
OUT_BOOTSTRAPS="$LOG_DIR/bootstraps-${STAMP}"
mkdir -p "$OUT_BOOTSTRAPS"
for arch in "${TARGET_ARCHES[@]}"; do
  SRC_ZIP="$PACKAGES_DIR/bootstrap-${arch}.zip"
  if [ ! -s "$SRC_ZIP" ]; then
    echo "ABORT: Expected bootstrap archive missing or empty: $SRC_ZIP" >&2
    exit 1
  fi
  cp -n "$SRC_ZIP" "$OUT_BOOTSTRAPS/bootstrap-${arch}.zip"
done

# Step 6: Presence, size, integrity & SHA256SUMS
step 6 "Generating and verifying SHA256SUMS"
(
  cd "$OUT_BOOTSTRAPS"
  sha256sum bootstrap-aarch64.zip bootstrap-arm.zip bootstrap-i686.zip bootstrap-x86_64.zip > SHA256SUMS
  sha256sum -c SHA256SUMS
)

# Step 7: Run CUYA security & prefix validator
step 7 "Running CUYA bootstrap security and prefix validator"
ANDROID_NDK_HOME="$NDK_DIR" "$SCRIPT_DIR/verify_custom_bootstrap.sh" "$OUT_BOOTSTRAPS"

# Step 8: Emit build manifest
step 8 "Writing artifact manifest: $MANIFEST_FILE"
{
  echo "CUYA_NATIVE_PIPELINE_MANIFEST"
  echo "timestamp_utc=$STAMP"
  echo "application_id=$TARGET_APP_ID"
  echo "prefix=$TARGET_PREFIX"
  echo "termux_app_sha=$REQUIRED_APP_SHA"
  echo "termux_packages_sha=$(git -C "$PACKAGES_DIR" rev-parse HEAD)"
  echo "ndk_version=$REQUIRED_NDK_VERSION"
  echo "bootstrap_dir=$OUT_BOOTSTRAPS"
  cat "$OUT_BOOTSTRAPS/SHA256SUMS"
} > "$MANIFEST_FILE"

# Step 9: Non-destructive staging fork bootstrap integration (refuses to overwrite existing staging)
step 9 "Integrating verified bootstraps into staging fork (non-destructive)"
if [ ! -d "$STAGING_DIR" ]; then
  CUYA_STAGING_DIR="$STAGING_DIR" TERMUX_UPSTREAM_DIR="$UPSTREAM_APP_DIR" "$SCRIPT_DIR/prepare_staging_fork.sh"
else
  echo "  [INFO] Existing staging dir preserved: $STAGING_DIR"
fi
for arch in "${TARGET_ARCHES[@]}"; do
  cp -n "$OUT_BOOTSTRAPS/bootstrap-${arch}.zip" "$STAGING_DIR/app/src/main/cpp/bootstrap-${arch}.zip" || {
    echo "  [INFO] bootstrap-${arch}.zip already present in staging; leaving untouched."
  }
done

# Step 10: Build native libraries + staging debug APK (no release signing)
step 10 "Building native libraries (including libtermux-bootstrap.so) and staging debug APK"
ANDROID_NDK_HOME="$NDK_DIR" CUYA_STAGING_DIR="$STAGING_DIR" CUYA_BOOTSTRAP_DIR="$OUT_BOOTSTRAPS" \
  "$SCRIPT_DIR/build_staging_native_libs.sh"
CUYA_SKIP_UPSTREAM_BOOTSTRAP_DOWNLOAD=1 \
  ANDROID_SDK_ROOT="$SDK_ROOT" \
  ANDROID_NDK_HOME="$NDK_DIR" \
  "$REPO_ROOT/gradlew" -p "$STAGING_DIR" --no-daemon :app:assembleDebug

# Automated debug APK audit (when APK output exists)
APK_DIR="$STAGING_DIR/app/build/outputs/apk/debug"
APKANALYZER="$SDK_ROOT/cmdline-tools/latest/bin/apkanalyzer"
mapfile -t APKS < <(find "$APK_DIR" -maxdepth 1 -name '*.apk' | sort)
if [ "${#APKS[@]}" -eq 0 ]; then
  echo "ABORT: No debug APK produced in $APK_DIR" >&2
  exit 1
fi
for apk in "${APKS[@]}"; do
  echo "  [INFO] Auditing APK: $apk ($(stat -c%s "$apk") bytes)"
  if [ -x "$APKANALYZER" ]; then
    ACTUAL_ID="$("$APKANALYZER" manifest application-id "$apk")"
    if [ "$ACTUAL_ID" != "$TARGET_APP_ID" ]; then
      echo "ABORT: APK applicationId mismatch ($ACTUAL_ID != $TARGET_APP_ID)" >&2
      exit 1
    fi
    echo "  [PASS] applicationId=$ACTUAL_ID"
  fi
  if unzip -Z1 "$apk" | grep -qE '\.(jks|keystore)$'; then
    echo "ABORT: Unexpected keystore file packaged inside APK!" >&2
    exit 1
  fi
  for lib in libtermux.so liblocal-socket.so libtermux-bootstrap.so; do
    if ! unzip -Z1 "$apk" | grep -q "lib/.*/${lib}$"; then
      echo "ABORT: Missing required native library $lib inside $apk" >&2
      exit 1
    fi
  done
  echo "  [PASS] All 3 required native libraries present in APK"
done

# Step 11: Final summary
step 11 "Pipeline complete"
echo "  Manifest : $MANIFEST_FILE"
echo "  Log      : $LOG_FILE"
echo "  APKs     : ${APKS[*]}"
echo "  Next     : Run docs/testing/ANDROID_DEVICE_TEST_CHECKLIST.md on real Android 10-16 hardware."
