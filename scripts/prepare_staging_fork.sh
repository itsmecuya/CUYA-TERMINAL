#!/usr/bin/env bash
# Creates an isolated local staging fork from pinned upstream termux/termux-app
# without modifying the main CUYA workspace (/app) or touching any GitHub remote.

set -euo pipefail

REQUIRED_SHA="e61a5bec9cb0a4b69476c35d08381a3ab94c6c4d"
UPSTREAM_DIR="${TERMUX_UPSTREAM_DIR:-/tmp/termux-app-upstream}"
STAGING_DIR="${CUYA_STAGING_DIR:-/tmp/cuya-termux-fork-staging}"
CUSTOM_APP_ID="${CUYA_APPLICATION_ID:-com.cuya.terminal}"
CUSTOM_APP_NAME="${CUYA_APP_NAME:-CUYA Terminal}"

echo "============================================================"
echo "CUYA TERMINAL MOD — Isolated Staging Fork Preparation"
echo "============================================================"
echo "Upstream dir : $UPSTREAM_DIR"
echo "Staging dir  : $STAGING_DIR"
echo "Target appId : $CUSTOM_APP_ID"
echo "Prefix path  : /data/data/${CUSTOM_APP_ID}/files/usr"
echo ""

if [ ! -d "$UPSTREAM_DIR/.git" ]; then
  echo "ABORT: Upstream clone missing at $UPSTREAM_DIR" >&2
  exit 1
fi

ACTUAL_SHA="$(git -C "$UPSTREAM_DIR" rev-parse HEAD)"
if [ "$ACTUAL_SHA" != "$REQUIRED_SHA" ]; then
  echo "ABORT: Upstream SHA mismatch ($ACTUAL_SHA != $REQUIRED_SHA)" >&2
  exit 1
fi

# Fresh isolated copy (never touches upstream or main workspace)
rm -rf "$STAGING_DIR"
mkdir -p "$STAGING_DIR"
cp -a "$UPSTREAM_DIR/." "$STAGING_DIR/"

# Strip git remote push ability in staging so accidental push is impossible
if [ -d "$STAGING_DIR/.git" ]; then
  git -C "$STAGING_DIR" remote remove origin 2>/dev/null || true
fi

# Validate Linux shebang headroom (BINPRM_BUF_SIZE = 128)
PREFIX_PATH="/data/data/${CUSTOM_APP_ID}/files/usr"
SHEBANG_LEN=$(( ${#PREFIX_PATH} + 18 ))
if [ "$SHEBANG_LEN" -ge 128 ]; then
  echo "ABORT: Prefix exceeds Linux BINPRM_BUF_SIZE (128 bytes): $SHEBANG_LEN" >&2
  exit 1
fi
echo "[OK] Shebang length check: ${SHEBANG_LEN}/128 bytes for #!/.../bin/env python3"

# Surgical edits using python3 (exact literal assertions — NO blind global replace)
python3 - "$STAGING_DIR" "$CUSTOM_APP_ID" "$CUSTOM_APP_NAME" "$PREFIX_PATH" <<'PYEOF'
import sys
from pathlib import Path

staging = Path(sys.argv[1])
app_id = sys.argv[2]
app_name = sys.argv[3]
prefix = sys.argv[4]

def patch_exact(path: Path, old: str, new: str, label: str):
    text = path.read_text(encoding="utf-8")
    if old not in text:
        raise RuntimeError(f"Expected anchor not found for {label} in {path}")
    count = text.count(old)
    if count != 1:
        raise RuntimeError(f"Anchor matched {count} times (expected 1) for {label} in {path}")
    path.write_text(text.replace(old, new, 1), encoding="utf-8")
    print(f"[PATCHED] {path.relative_to(staging)} — {label}")

# 1) app/build.gradle: keep namespace "com.termux" so JNI symbols stay exact;
#    set applicationId, manifestPlaceholders, and guard downloadBootstraps.
app_gradle = staging / "app/build.gradle"
patch_exact(
    app_gradle,
    '    defaultConfig {\n        minSdkVersion project.properties.minSdkVersion.toInteger()',
    f'    defaultConfig {{\n        applicationId "{app_id}"\n        minSdkVersion project.properties.minSdkVersion.toInteger()',
    "set applicationId while keeping namespace com.termux"
)
patch_exact(
    app_gradle,
    'manifestPlaceholders.TERMUX_PACKAGE_NAME = "com.termux"',
    f'manifestPlaceholders.TERMUX_PACKAGE_NAME = "{app_id}"',
    "update manifestPlaceholders.TERMUX_PACKAGE_NAME"
)
patch_exact(
    app_gradle,
    'manifestPlaceholders.TERMUX_APP_NAME = "Termux"',
    f'manifestPlaceholders.TERMUX_APP_NAME = "{app_name}"',
    "update manifestPlaceholders.TERMUX_APP_NAME"
)
patch_exact(
    app_gradle,
    'variant.javaCompileProvider.get().dependsOn(downloadBootstraps)',
    'if (System.getenv("CUYA_SKIP_UPSTREAM_BOOTSTRAP_DOWNLOAD") != "1") { variant.javaCompileProvider.get().dependsOn(downloadBootstraps) }',
    "guard downloadBootstraps so custom CUYA bootstraps are never overwritten"
)

# 2) TermuxConstants.java: update app name & package/sandbox constants,
#    AND keep Java class-name constants bound to JAVA_NAMESPACE ("com.termux")!
constants = staging / "termux-shared/src/main/java/com/termux/shared/termux/TermuxConstants.java"
patch_exact(
    constants,
    'public static final String TERMUX_APP_NAME = "Termux"; // Default: "Termux"',
    f'public static final String TERMUX_APP_NAME = "{app_name}"; // CUYA custom fork',
    "update TERMUX_APP_NAME"
)
patch_exact(
    constants,
    'public static final String TERMUX_PACKAGE_NAME = "com.termux"; // Default: "com.termux"',
    f'public static final String TERMUX_JAVA_NAMESPACE = "com.termux"; // Preserved for JNI/class resolution\n    public static final String TERMUX_PACKAGE_NAME = "{app_id}"; // CUYA custom prefix package',
    "add TERMUX_JAVA_NAMESPACE and set TERMUX_PACKAGE_NAME"
)

# Rebind class-name constants to TERMUX_JAVA_NAMESPACE so BuildConfig / Activities / Services
# continue resolving to com.termux.* Java classes while applicationId is com.cuya.terminal.
class_bindings = [
    ('BUILD_CONFIG_CLASS_NAME = TERMUX_PACKAGE_NAME + ".BuildConfig"',
     'BUILD_CONFIG_CLASS_NAME = TERMUX_JAVA_NAMESPACE + ".BuildConfig"'),
    ('FILE_SHARE_RECEIVER_ACTIVITY_CLASS_NAME = TERMUX_PACKAGE_NAME + ".app.api.file.FileShareReceiverActivity"',
     'FILE_SHARE_RECEIVER_ACTIVITY_CLASS_NAME = TERMUX_JAVA_NAMESPACE + ".app.api.file.FileShareReceiverActivity"'),
    ('FILE_VIEW_RECEIVER_ACTIVITY_CLASS_NAME = TERMUX_PACKAGE_NAME + ".app.api.file.FileViewReceiverActivity"',
     'FILE_VIEW_RECEIVER_ACTIVITY_CLASS_NAME = TERMUX_JAVA_NAMESPACE + ".app.api.file.FileViewReceiverActivity"'),
    ('TERMUX_ACTIVITY_NAME = TERMUX_PACKAGE_NAME + ".app.TermuxActivity"',
     'TERMUX_ACTIVITY_NAME = TERMUX_JAVA_NAMESPACE + ".app.TermuxActivity"'),
    ('TERMUX_SETTINGS_ACTIVITY_NAME = TERMUX_PACKAGE_NAME + ".app.activities.SettingsActivity"',
     'TERMUX_SETTINGS_ACTIVITY_NAME = TERMUX_JAVA_NAMESPACE + ".app.activities.SettingsActivity"'),
    ('TERMUX_SERVICE_NAME = TERMUX_PACKAGE_NAME + ".app.TermuxService"',
     'TERMUX_SERVICE_NAME = TERMUX_JAVA_NAMESPACE + ".app.TermuxService"'),
    ('RUN_COMMAND_SERVICE_NAME = TERMUX_PACKAGE_NAME + ".app.RunCommandService"',
     'RUN_COMMAND_SERVICE_NAME = TERMUX_JAVA_NAMESPACE + ".app.RunCommandService"'),
]
for old, new in class_bindings:
    patch_exact(constants, old, new, f"rebind {old.split(' =')[0]} to TERMUX_JAVA_NAMESPACE")

# 3) termux-shared/src/main/res/values/strings.xml XML entities
strings_xml = staging / "termux-shared/src/main/res/values/strings.xml"
patch_exact(
    strings_xml,
    '<!ENTITY TERMUX_PACKAGE_NAME "com.termux">',
    f'<!ENTITY TERMUX_PACKAGE_NAME "{app_id}">',
    "update XML ENTITY TERMUX_PACKAGE_NAME"
)
patch_exact(
    strings_xml,
    '<!ENTITY TERMUX_APP_NAME "Termux">',
    f'<!ENTITY TERMUX_APP_NAME "{app_name}">',
    "update XML ENTITY TERMUX_APP_NAME"
)
patch_exact(
    strings_xml,
    '<!ENTITY TERMUX_PREFIX_DIR_PATH "/data/data/com.termux/files/usr">',
    f'<!ENTITY TERMUX_PREFIX_DIR_PATH "{prefix}">',
    "update XML ENTITY TERMUX_PREFIX_DIR_PATH"
)
PYEOF

echo ""
echo "=== Remaining literal /data/data/com.termux comments/refs in staging ==="
grep -rnI "/data/data/com.termux" \
  "$STAGING_DIR/app/src/main" \
  "$STAGING_DIR/termux-shared/src/main" \
  "$STAGING_DIR/terminal-emulator/src/main" \
  "$STAGING_DIR/terminal-view/src/main" 2>/dev/null | wc -l | xargs -I{} echo "Count (mostly Javadoc comment examples): {}"
echo "NOTE: Review remaining occurrences manually before release — Javadoc examples do not affect runtime paths."

echo ""
echo "=== Staging fork git remote check ==="
git -C "$STAGING_DIR" remote -v || true
echo "STAGING READY at: $STAGING_DIR"
