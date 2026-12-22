#!/usr/bin/env bash
# Comprehensive security & integrity validator for custom CUYA bootstrap archives.
# Validates: SHA-256, official com.termux rejection, SYMLINKS.txt, sources.list,
# shebang length/prefix, dpkg/status metadata, ELF architecture, PT_INTERP, and RUNPATH.
# NEVER disables checksum verification or creates fake archives.

set -euo pipefail

EXPECTED_PREFIX="${CUYA_PREFIX_PATH:-/data/data/com.cuya.terminal/files/usr}"
FORBIDDEN_PREFIX="/data/data/com.termux/files/usr"
BOOTSTRAP_DIR=""
TARGET_ARCHES="aarch64 arm i686 x86_64"
READELF_BIN=""

if [ -n "${ANDROID_NDK_HOME:-}" ]; then
  READELF_BIN="$(ls "$ANDROID_NDK_HOME"/toolchains/llvm/prebuilt/*/bin/llvm-readelf 2>/dev/null | head -n 1 || true)"
elif [ -d "${ANDROID_SDK_ROOT:-/opt/android/sdk}/ndk" ]; then
  READELF_BIN="$(ls "${ANDROID_SDK_ROOT:-/opt/android/sdk}"/ndk/*/toolchains/llvm/prebuilt/*/bin/llvm-readelf 2>/dev/null | head -n 1 || true)"
fi

while [ $# -gt 0 ]; do
  case "$1" in
    --arch) TARGET_ARCHES="$2"; shift 2 ;;
    --expected-prefix) EXPECTED_PREFIX="$2"; shift 2 ;;
    -h|--help)
      echo "Usage: $(basename "$0") [--arch ARCH] [--expected-prefix PATH] <bootstrap_dir>"
      exit 0
      ;;
    *) BOOTSTRAP_DIR="$1"; shift ;;
  esac
done

if [ -z "$BOOTSTRAP_DIR" ] || [ ! -d "$BOOTSTRAP_DIR" ]; then
  echo "Usage: $(basename "$0") [--arch ARCH] [--expected-prefix PATH] <bootstrap_dir>" >&2
  exit 2
fi

# Official Termux apt-android-7 (2026.02.12-r1) & apt-android-5 SHA-256 hashes (rejected in custom mode)
OFFICIAL_HASHES="ea2aeba8819e517db711f8c32369e89e7c52cee73e07930ff91185e1ab93f4f3 a38f4d3b2f735f83be2bf54eff463e86dc32a3e2f9f861c1557c4378d249c018 f5bc0b025b9f3b420b5fcaeefc064f888f5f22a0d6fd7090f4aac0c33eb3555b b7fd0f2e3a4de534be3144f9f91acc768630fc463eaf134ab2e64c545e834f7a 913609d439415c828c5640be1b0561467e539cb1c7080662decaaca2fb4820e7 26bfb45304c946170db69108e5eb6e3641aad751406ce106c80df80cad2eccf8 46dcfeb5eef67ba765498db9fe4c50dc4690805139aa0dd141a9d8ee0693cd27 615b590679ee6cd885b7fd2ff9473c845e920f9b422f790bb158c63fe42b8481"

expected_elf_machine() {
  case "$1" in
    aarch64) echo "AArch64" ;;
    arm) echo "ARM" ;;
    i686) echo "Intel 80386" ;;
    x86_64) echo "Advanced Micro Devices X86-64" ;;
  esac
}

expected_elf_interp() {
  case "$1" in
    aarch64|x86_64) echo "/system/bin/linker64" ;;
    arm|i686) echo "/system/bin/linker" ;;
  esac
}

FAIL=0
WARN=0
pass() { printf "  [PASS] %s\n" "$1"; }
warn() { printf "  [WARN] %s\n" "$1"; WARN=$((WARN + 1)); }
fail() { printf "  [FAIL] %s\n" "$1"; FAIL=$((FAIL + 1)); }

echo "============================================================"
echo "CUYA Custom Bootstrap Security & Prefix Validator"
echo "============================================================"
echo "Bootstrap dir   : $BOOTSTRAP_DIR"
echo "Expected prefix : $EXPECTED_PREFIX"
echo "Target arch(es) : $TARGET_ARCHES"
echo "ELF tool        : ${READELF_BIN:-UNAVAILABLE}"
echo ""

TMP_EXTRACT="$(mktemp -d /tmp/cuya-bs-inspect.XXXXXXXX)"
trap 'rm -rf "$TMP_EXTRACT"' EXIT

for arch in $TARGET_ARCHES; do
  echo "--- Checking bootstrap-${arch}.zip ---"
  zip="$BOOTSTRAP_DIR/bootstrap-${arch}.zip"
  if [ ! -f "$zip" ]; then
    fail "Missing $zip"
    continue
  fi

  hash="$(sha256sum "$zip" | awk '{print $1}')"
  size="$(stat -c%s "$zip")"
  echo "  [INFO] size=${size} bytes sha256=${hash}"

  # 1) Reject official com.termux bootstrap hashes when in custom mode
  if [ "$EXPECTED_PREFIX" != "$FORBIDDEN_PREFIX" ]; then
    if echo " $OFFICIAL_HASHES " | grep -q " $hash "; then
      fail "Archive matches official com.termux bootstrap SHA-256 — rejected for custom prefix!"
    else
      pass "SHA-256 does not match official com.termux bootstrap"
    fi
  fi

  # 2) Extract into ephemeral temp dir for deep inspection
  ARCH_DIR="$TMP_EXTRACT/$arch"
  mkdir -p "$ARCH_DIR"
  if ! unzip -q "$zip" -d "$ARCH_DIR"; then
    fail "Failed to unzip $zip"
    continue
  fi

  # 3) SYMLINKS.txt validation
  if [ -f "$ARCH_DIR/SYMLINKS.txt" ]; then
    if [ "$EXPECTED_PREFIX" != "$FORBIDDEN_PREFIX" ] && grep -q "$FORBIDDEN_PREFIX" "$ARCH_DIR/SYMLINKS.txt"; then
      fail "SYMLINKS.txt contains forbidden prefix $FORBIDDEN_PREFIX"
    else
      pass "SYMLINKS.txt present and clean of forbidden prefix"
    fi
  else
    fail "Missing required SYMLINKS.txt"
  fi

  # 4) etc/apt/sources.list validation
  SOURCES="$ARCH_DIR/etc/apt/sources.list"
  if [ -f "$SOURCES" ]; then
    if grep -qE "\[trusted=yes\]|http://" "$SOURCES"; then
      fail "sources.list contains insecure HTTP or [trusted=yes]"
    elif grep -qE "<[A-Z_]+>" "$SOURCES"; then
      fail "sources.list contains unconfigured placeholder token"
    elif [ "$EXPECTED_PREFIX" != "$FORBIDDEN_PREFIX" ] && grep -q "packages.termux.dev" "$SOURCES"; then
      fail "sources.list points to incompatible official packages.termux.dev"
    elif ! grep -q "https://" "$SOURCES"; then
      fail "sources.list missing required HTTPS repository URL"
    elif ! grep -q "signed-by=" "$SOURCES"; then
      fail "sources.list missing explicit signed-by keyring constraint"
    else
      pass "sources.list complies with HTTPS, signed-by, and prefix isolation"
    fi
  else
    warn "etc/apt/sources.list not found in archive"
  fi

  # 5) Package metadata validation (var/lib/dpkg/status)
  if [ -s "$ARCH_DIR/var/lib/dpkg/status" ]; then
    pass "dpkg metadata present (var/lib/dpkg/status)"
  else
    fail "Missing or empty var/lib/dpkg/status"
  fi

  # 6) Text shebang inspection inside bin/ (prefix leak + 128-byte BINPRM_BUF_SIZE)
  SHEBANG_FAIL=0
  if [ -d "$ARCH_DIR/bin" ]; then
    while IFS= read -r -d '' f; do
      first_line="$(head -c 200 "$f" 2>/dev/null | head -n 1 | tr -d '\0')"
      case "$first_line" in
        "#!"*)
          if [ "${#first_line}" -ge 128 ]; then
            fail "Shebang exceeds 127 bytes in ${f#$ARCH_DIR/}: ${#first_line} bytes"
            SHEBANG_FAIL=1
          fi
          if [ "$EXPECTED_PREFIX" != "$FORBIDDEN_PREFIX" ] && echo "$first_line" | grep -q "$FORBIDDEN_PREFIX"; then
            fail "Shebang references forbidden prefix in ${f#$ARCH_DIR/}: $first_line"
            SHEBANG_FAIL=1
          fi
          ;;
      esac
    done < <(find "$ARCH_DIR/bin" -type f -print0)
    [ "$SHEBANG_FAIL" -eq 0 ] && pass "All bin/ shebangs valid (<128 bytes, no forbidden prefix)"
  fi

  # 7) ELF architecture, PT_INTERP, and RUNPATH validation
  if [ -n "$READELF_BIN" ] && [ -d "$ARCH_DIR/bin" ]; then
    EXP_MACH="$(expected_elf_machine "$arch")"
    EXP_INTERP="$(expected_elf_interp "$arch")"
    ELF_COUNT=0
    ELF_FAIL=0
    while IFS= read -r -d '' f; do
      if [ "$(head -c 4 "$f" 2>/dev/null | od -An -tx1 | tr -d ' \n')" = "7f454c46" ]; then
        ELF_COUNT=$((ELF_COUNT + 1))
        MACH="$("$READELF_BIN" -h "$f" | awk -F: '/Machine:/{gsub(/^ +| +$/, "", $2); print $2}')"
        if [ "$MACH" != "$EXP_MACH" ]; then
          fail "ELF machine mismatch in ${f#$ARCH_DIR/}: got '$MACH', expected '$EXP_MACH'"
          ELF_FAIL=1
        fi
        INTERP="$("$READELF_BIN" -l "$f" | sed -n 's/.*Requesting program interpreter: \([^]]*\).*/\1/p' | head -n 1)"
        if [ -n "$INTERP" ] && [ "$INTERP" != "$EXP_INTERP" ]; then
          fail "ELF interpreter mismatch in ${f#$ARCH_DIR/}: got '$INTERP', expected '$EXP_INTERP'"
          ELF_FAIL=1
        fi
        RUNPATH="$("$READELF_BIN" -d "$f" | grep -E "RPATH|RUNPATH" || true)"
        if [ "$EXPECTED_PREFIX" != "$FORBIDDEN_PREFIX" ] && echo "$RUNPATH" | grep -qE "$FORBIDDEN_PREFIX|/home/builder"; then
          fail "ELF RUNPATH/RPATH contains forbidden or host path in ${f#$ARCH_DIR/}: $RUNPATH"
          ELF_FAIL=1
        fi
      fi
    done < <(find "$ARCH_DIR/bin" -type f -print0)
    if [ "$ELF_COUNT" -eq 0 ]; then
      warn "No ELF binaries found in bin/ to inspect"
    elif [ "$ELF_FAIL" -eq 0 ]; then
      pass "Inspected $ELF_COUNT ELF binary(ies): machine=$EXP_MACH, interp=$EXP_INTERP, clean RUNPATH"
    fi
  fi
done

# 8) SHA256SUMS verification (when present)
if [ -f "$BOOTSTRAP_DIR/SHA256SUMS" ]; then
  if (cd "$BOOTSTRAP_DIR" && sha256sum -c SHA256SUMS >/dev/null 2>&1); then
    pass "SHA256SUMS checksum verification passed"
  else
    fail "SHA256SUMS verification failed"
  fi
  for arch in $TARGET_ARCHES; do
    if ! grep -q "bootstrap-${arch}.zip" "$BOOTSTRAP_DIR/SHA256SUMS"; then
      fail "SHA256SUMS is missing entry for bootstrap-${arch}.zip"
    fi
  done
else
  warn "SHA256SUMS file not present in $BOOTSTRAP_DIR"
fi

echo ""
printf "Summary: %d failure(s), %d warning(s)\n" "$FAIL" "$WARN"
[ "$FAIL" -eq 0 ] || exit 1
echo "RESULT: PASS"
