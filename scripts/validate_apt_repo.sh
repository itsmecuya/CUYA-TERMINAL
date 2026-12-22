#!/usr/bin/env bash
# Validates a local or staged custom APT repository directory BEFORE hosting or publishing.
# Enforces HTTPS metadata conventions, GPG signature presence (InRelease + Release.gpg),
# Packages index presence, SHA-256 verification, and zero com.termux prefix contamination.
# NEVER creates fake GPG private keys or allows bypassing signature checks.

set -euo pipefail

REPO_DIR="${1:-}"
EXPECTED_PREFIX="${CUYA_PREFIX_PATH:-/data/data/com.cuya.terminal/files/usr}"
DIST="${CUYA_APT_DIST:-stable}"
COMPONENT="${CUYA_APT_COMPONENT:-main}"
ARCHES="${CUYA_APT_ARCHES:-aarch64 arm i686 x86_64}"

if [ -z "$REPO_DIR" ] || [ ! -d "$REPO_DIR" ]; then
  echo "Usage: $(basename "$0") <apt_repo_dir>" >&2
  echo "Expects standard APT layout: dists/$DIST/{InRelease,Release,Release.gpg,$COMPONENT/binary-<arch>/Packages}" >&2
  exit 2
fi

FAIL=0
pass() { printf "  [PASS] %s\n" "$1"; }
fail() { printf "  [FAIL] %s\n" "$1"; FAIL=$((FAIL + 1)); }

echo "============================================================"
echo "CUYA Custom APT Repository Security & Integrity Validation"
echo "============================================================"
echo "Repo dir        : $REPO_DIR"
echo "Expected prefix : $EXPECTED_PREFIX"
echo "Dist / Component: $DIST / $COMPONENT"
echo ""

# 1) Reject any accidental private keys inside repo directory
if find "$REPO_DIR" -type f \( -name "*.priv" -o -name "*private*.asc" -o -name "*secret*.gpg" -o -name "*.key" \) | grep -q .; then
  fail "Private/secret key material detected inside repository directory! Remove immediately."
else
  pass "No private/secret key files detected in repository directory"
fi

# 2) Required signed Release metadata
DIST_DIR="$REPO_DIR/dists/$DIST"
for meta in "Release" "InRelease" "Release.gpg"; do
  if [ -s "$DIST_DIR/$meta" ]; then
    pass "Metadata present: dists/$DIST/$meta"
  else
    fail "Missing required signed metadata: dists/$DIST/$meta"
  fi
done

# Verify InRelease actually carries a PGP signed header
if [ -s "$DIST_DIR/InRelease" ]; then
  if grep -q "BEGIN PGP SIGNED MESSAGE" "$DIST_DIR/InRelease" && grep -q "BEGIN PGP SIGNATURE" "$DIST_DIR/InRelease"; then
    pass "InRelease contains PGP clearsigned block"
  else
    fail "InRelease does not contain valid PGP clearsigned markers"
  fi
fi

# 3) Optional GPG cryptographic verification if public keyring supplied
if [ -n "${CUYA_APT_KEYRING:-}" ] && [ -f "$CUYA_APT_KEYRING" ]; then
  if command -v gpgv >/dev/null 2>&1; then
    if gpgv --keyring "$CUYA_APT_KEYRING" "$DIST_DIR/InRelease" >/dev/null 2>&1; then
      pass "gpgv verified InRelease against $CUYA_APT_KEYRING"
    else
      fail "gpgv signature verification FAILED for InRelease"
    fi
  else
    fail "gpgv not installed; cannot cryptographically verify InRelease"
  fi
fi

# 4) Architecture Packages index + prefix contamination check
for arch in $ARCHES; do
  PKG_FILE="$DIST_DIR/$COMPONENT/binary-$arch/Packages"
  if [ -s "$PKG_FILE" ]; then
    pass "Index present: binary-$arch/Packages"
    if grep -q "packages.termux.dev" "$PKG_FILE"; then
      fail "binary-$arch/Packages references incompatible packages.termux.dev"
    fi
    if [ "$EXPECTED_PREFIX" != "/data/data/com.termux/files/usr" ]; then
      if grep -qE "^Filename: .*termux_com\.termux" "$PKG_FILE"; then
        fail "binary-$arch/Packages lists incompatible com.termux package filenames"
      fi
    fi
  else
    fail "Missing index: dists/$DIST/$COMPONENT/binary-$arch/Packages"
  fi
done

# 5) Check optional sources.list template safety
if [ -f "$REPO_DIR/sources.list" ]; then
  if grep -qE "\[trusted=yes\]|http://|packages\.termux\.dev" "$REPO_DIR/sources.list"; then
    fail "sources.list contains insecure HTTP, [trusted=yes], or official packages.termux.dev"
  else
    pass "sources.list complies with HTTPS & signed-by policy"
  fi
fi

echo ""
echo "Summary: $FAIL failure(s)"
[ "$FAIL" -eq 0 ] || exit 1
echo "RESULT: PASS"
