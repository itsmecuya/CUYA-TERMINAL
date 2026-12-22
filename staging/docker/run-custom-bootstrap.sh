#!/usr/bin/env bash
# Reproducible local Docker runner for building CUYA custom bootstrap archives
# using the audited upstream termux/termux-packages commit.
# Does NOT touch /app, does NOT create fake archives, does NOT push to GitHub.

set -euo pipefail

TERMUX_PACKAGES_SHA="586fee136a51a87e0fdd434924c594848635b35b"
PACKAGES_DIR="${1:-}"
ARCHES="${2:-aarch64 arm i686 x86_64}"

if [ -z "$PACKAGES_DIR" ] || [ ! -d "$PACKAGES_DIR" ]; then
  echo "Usage: $(basename "$0") <path-to-termux-packages-clone> [\"aarch64 arm i686 x86_64\"]" >&2
  exit 2
fi

if ! command -v docker >/dev/null 2>&1 || ! docker info >/dev/null 2>&1; then
  echo "ABORT: docker is not installed or daemon is not reachable on this machine." >&2
  echo "       Run this script on a Linux host or CI runner with Docker running." >&2
  exit 1
fi

ACTUAL_SHA="$(git -C "$PACKAGES_DIR" rev-parse HEAD 2>/dev/null || echo 'UNKNOWN')"
if [ "$ACTUAL_SHA" != "$TERMUX_PACKAGES_SHA" ]; then
  echo "ABORT: termux-packages HEAD is $ACTUAL_SHA (expected pinned $TERMUX_PACKAGES_SHA)." >&2
  echo "       Checkout the pinned SHA for reproducible results." >&2
  exit 1
fi

ZIP_LIST=()
for arch in $ARCHES; do
  echo "=== Building custom CUYA bootstrap for $arch ==="
  (
    cd "$PACKAGES_DIR"
    ./scripts/run-docker.sh env \
      TERMUX_APP__PACKAGE_NAME="com.cuya.terminal" \
      TERMUX__ROOTFS="/data/data/com.cuya.terminal/files" \
      TERMUX__PREFIX="/data/data/com.cuya.terminal/files/usr" \
      TERMUX__HOME="/data/data/com.cuya.terminal/files/home" \
      TERMUX_APPS_DIR="/data/data/com.cuya.terminal/files/apps" \
      TERMUX_PACKAGE_FORMAT="debian" \
      ./scripts/build-bootstraps.sh --architectures "$arch"
  )
  ZIP_LIST+=("bootstrap-${arch}.zip")
done

echo "=== Generating SHA256SUMS ==="
(
  cd "$PACKAGES_DIR"
  sha256sum "${ZIP_LIST[@]}" > SHA256SUMS
  sha256sum -c SHA256SUMS
)
echo "Done. Next run: ./scripts/verify_custom_bootstrap.sh \"$PACKAGES_DIR\""
