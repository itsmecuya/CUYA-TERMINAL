#!/usr/bin/env bash
# Initializes an empty custom APT repository directory structure + safe sources.list
# for CUYA TERMINAL MOD without generating fake production GPG keys or embedding secrets.

set -euo pipefail

REPO_DIR="${1:-}"
APT_HOST="${2:-}"
EXPECTED_PREFIX="${CUYA_PREFIX_PATH:-/data/data/com.cuya.terminal/files/usr}"
DIST="${CUYA_APT_DIST:-stable}"
COMPONENT="${CUYA_APT_COMPONENT:-main}"

if [ -z "$REPO_DIR" ] || [ -z "$APT_HOST" ]; then
  echo "Usage: $(basename "$0") <output_repo_dir> <https-host-e.g.-apt.yourdomain.com>" >&2
  exit 2
fi

if echo "$APT_HOST" | grep -qE "^http://|packages\.termux\.dev|<|>"; then
  echo "ABORT: Invalid APT host '$APT_HOST'. Must be a real HTTPS host (not packages.termux.dev or placeholder)." >&2
  exit 1
fi

for arch in aarch64 arm i686 x86_64; do
  mkdir -p "$REPO_DIR/dists/$DIST/$COMPONENT/binary-$arch"
done
mkdir -p "$REPO_DIR/pool/$COMPONENT" "$REPO_DIR/conf"

cat > "$REPO_DIR/conf/distributions" <<EOF
Origin: CUYA Terminal Mod
Label: CUYA Terminal Mod APT
Suite: $DIST
Codename: $DIST
Architectures: aarch64 arm i686 x86_64
Components: $COMPONENT
Description: Custom-prefix Termux packages for com.cuya.terminal ($EXPECTED_PREFIX)
SignWith: <SET_REAL_GPG_KEY_FINGERPRINT_IN_CI>
EOF

cat > "$REPO_DIR/sources.list" <<EOF
deb [signed-by=$EXPECTED_PREFIX/etc/apt/trusted.gpg.d/cuya-archive-keyring.gpg] https://$APT_HOST/termux-main $DIST $COMPONENT
EOF

echo "Initialized APT repository skeleton at: $REPO_DIR"
echo "NEXT (manual on secure CI/host with real GPG key — NEVER commit private key):"
echo "  1. Replace <SET_REAL_GPG_KEY_FINGERPRINT_IN_CI> in $REPO_DIR/conf/distributions."
echo "  2. Import custom-prefix .deb files with: reprepro -b \"$REPO_DIR\" includedeb $DIST <file.deb>"
echo "  3. Validate before upload with: ./scripts/validate_apt_repo.sh \"$REPO_DIR\""
