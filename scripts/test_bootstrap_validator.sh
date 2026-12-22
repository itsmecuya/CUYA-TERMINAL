#!/usr/bin/env bash
# Automated positive + negative self-tests for verify_custom_bootstrap.sh and validate_apt_repo.sh.
# Uses ephemeral /tmp fixtures that are ALWAYS deleted on exit (never saved as real bootstraps/repos).

set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
VERIFY_BS="$SCRIPT_DIR/verify_custom_bootstrap.sh"
VALIDATE_APT="$SCRIPT_DIR/validate_apt_repo.sh"

TMP_ROOT="$(mktemp -d /tmp/cuya-validator-selftest.XXXXXXXX)"
trap 'rm -rf "$TMP_ROOT"' EXIT

PASSED=0
FAILED=0

assert_exit() {
  local label="$1"
  local expected="$2"
  shift 2
  set +e
  "$@" >/dev/null 2>&1
  local actual=$?
  set -e
  if [ "$actual" -eq "$expected" ]; then
    echo "  [PASS] $label (exit=$actual)"
    PASSED=$((PASSED + 1))
  else
    echo "  [FAIL] $label (expected exit=$expected, got exit=$actual)"
    FAILED=$((FAILED + 1))
  fi
}

make_fixture_zip() {
  local out_zip="$1"
  local symlinks="$2"
  local sources="$3"
  local shebang="$4"
  local with_dpkg="$5"
  local stage="$TMP_ROOT/stage_$(basename "$out_zip" .zip)_$RANDOM"
  mkdir -p "$stage/etc/apt" "$stage/var/lib/dpkg" "$stage/bin"
  printf "%s\n" "$symlinks" > "$stage/SYMLINKS.txt"
  printf "%s\n" "$sources" > "$stage/etc/apt/sources.list"
  printf "%s\necho ok\n" "$shebang" > "$stage/bin/test-script"
  chmod +x "$stage/bin/test-script"
  if [ "$with_dpkg" = "yes" ]; then
    printf "Package: bash\nStatus: install ok installed\nVersion: 5.2\n" > "$stage/var/lib/dpkg/status"
  fi
  (cd "$stage" && zip -q -r "$out_zip" .)
}

VALID_SYMLINKS="/data/data/com.cuya.terminal/files/usr/bin/bash←./bin/sh"
VALID_SOURCES="deb [signed-by=/data/data/com.cuya.terminal/files/usr/etc/apt/trusted.gpg.d/cuya-archive-keyring.gpg] https://apt.example.com/termux-main stable main"
VALID_SHEBANG="#!/data/data/com.cuya.terminal/files/usr/bin/env python3"

echo "=== Running verify_custom_bootstrap.sh self-tests ==="

# 1) Valid fixture -> exit 0
D1="$TMP_ROOT/bs_valid"
mkdir -p "$D1"
make_fixture_zip "$D1/bootstrap-aarch64.zip" "$VALID_SYMLINKS" "$VALID_SOURCES" "$VALID_SHEBANG" "yes"
(cd "$D1" && sha256sum bootstrap-aarch64.zip > SHA256SUMS)
assert_exit "valid custom bootstrap fixture accepted" 0 "$VERIFY_BS" --arch aarch64 "$D1"

# 2) Contaminated SYMLINKS.txt -> exit 1
D2="$TMP_ROOT/bs_bad_symlink"
mkdir -p "$D2"
make_fixture_zip "$D2/bootstrap-aarch64.zip" "/data/data/com.termux/files/usr/bin/bash←./bin/sh" "$VALID_SOURCES" "$VALID_SHEBANG" "yes"
assert_exit "forbidden com.termux SYMLINKS.txt rejected" 1 "$VERIFY_BS" --arch aarch64 "$D2"

# 3) Official packages.termux.dev sources.list -> exit 1
D3="$TMP_ROOT/bs_bad_sources"
mkdir -p "$D3"
make_fixture_zip "$D3/bootstrap-aarch64.zip" "$VALID_SYMLINKS" "deb https://packages.termux.dev/apt/termux-main stable main" "$VALID_SHEBANG" "yes"
assert_exit "official packages.termux.dev sources.list rejected" 1 "$VERIFY_BS" --arch aarch64 "$D3"

# 4) Insecure http:// or [trusted=yes] -> exit 1
D4="$TMP_ROOT/bs_insecure_apt"
mkdir -p "$D4"
make_fixture_zip "$D4/bootstrap-aarch64.zip" "$VALID_SYMLINKS" "deb [trusted=yes] http://apt.example.com/termux-main stable main" "$VALID_SHEBANG" "yes"
assert_exit "insecure HTTP and [trusted=yes] rejected" 1 "$VERIFY_BS" --arch aarch64 "$D4"

# 5) Overlong shebang >= 128 bytes -> exit 1
D5="$TMP_ROOT/bs_long_shebang"
mkdir -p "$D5"
LONG_SHEBANG="#!/data/data/com.cuya.terminal/files/usr/bin/$(printf 'a%.0s' $(seq 1 95))"
make_fixture_zip "$D5/bootstrap-aarch64.zip" "$VALID_SYMLINKS" "$VALID_SOURCES" "$LONG_SHEBANG" "yes"
assert_exit "shebang >= 128 bytes rejected" 1 "$VERIFY_BS" --arch aarch64 "$D5"

# 6) Missing var/lib/dpkg/status -> exit 1
D6="$TMP_ROOT/bs_no_dpkg"
mkdir -p "$D6"
make_fixture_zip "$D6/bootstrap-aarch64.zip" "$VALID_SYMLINKS" "$VALID_SOURCES" "$VALID_SHEBANG" "no"
assert_exit "missing dpkg status rejected" 1 "$VERIFY_BS" --arch aarch64 "$D6"

# 7) Tampered SHA256SUMS -> exit 1
D7="$TMP_ROOT/bs_bad_sha"
mkdir -p "$D7"
make_fixture_zip "$D7/bootstrap-aarch64.zip" "$VALID_SYMLINKS" "$VALID_SOURCES" "$VALID_SHEBANG" "yes"
echo "0000000000000000000000000000000000000000000000000000000000000000  bootstrap-aarch64.zip" > "$D7/SHA256SUMS"
assert_exit "tampered SHA256SUMS rejected" 1 "$VERIFY_BS" --arch aarch64 "$D7"

echo ""
echo "=== Running validate_apt_repo.sh self-tests ==="

# 8) Valid APT structure with clearsigned markers -> exit 0
R1="$TMP_ROOT/apt_valid"
for arch in aarch64 arm i686 x86_64; do
  mkdir -p "$R1/dists/stable/main/binary-$arch"
  printf "Package: bash\nVersion: 5.2\nFilename: pool/main/b/bash/bash.deb\n" > "$R1/dists/stable/main/binary-$arch/Packages"
done
printf "Suite: stable\n" > "$R1/dists/stable/Release"
printf "sig\n" > "$R1/dists/stable/Release.gpg"
printf '%s\n' "-----BEGIN PGP SIGNED MESSAGE-----" "Hash: SHA256" "Suite: stable" "-----BEGIN PGP SIGNATURE-----" "test" "-----END PGP SIGNATURE-----" > "$R1/dists/stable/InRelease"
printf "%s\n" "$VALID_SOURCES" > "$R1/sources.list"
assert_exit "valid APT layout accepted" 0 "$VALIDATE_APT" "$R1"

# 9) Private key leaked into repo -> exit 1
R2="$TMP_ROOT/apt_privkey"
cp -a "$R1" "$R2"
echo "secret" > "$R2/private.key"
assert_exit "leaked private key in APT repo rejected" 1 "$VALIDATE_APT" "$R2"

# 10) packages.termux.dev in sources.list -> exit 1
R3="$TMP_ROOT/apt_official_host"
cp -a "$R1" "$R3"
echo "deb https://packages.termux.dev/apt/termux-main stable main" > "$R3/sources.list"
assert_exit "official packages.termux.dev in APT repo rejected" 1 "$VALIDATE_APT" "$R3"

echo ""
printf "Self-test summary: %d passed, %d failed\n" "$PASSED" "$FAILED"
[ "$FAILED" -eq 0 ] || exit 1
