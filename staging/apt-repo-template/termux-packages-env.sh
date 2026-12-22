#!/usr/bin/env bash
# Environment variables for rebuilding termux/termux-packages for CUYA custom prefix.
# Source this file inside a local termux-packages CI workspace BEFORE running build-package.sh
# or scripts/build-bootstraps.sh. DO NOT pass -i or -I flags to build-package.sh.

export TERMUX_APP__PACKAGE_NAME="com.cuya.terminal"
export TERMUX__ROOTFS="/data/data/com.cuya.terminal/files"
export TERMUX__PREFIX="/data/data/com.cuya.terminal/files/usr"
export TERMUX__HOME="/data/data/com.cuya.terminal/files/home"
export TERMUX_APPS_DIR="/data/data/com.cuya.terminal/files/apps"
export TERMUX_PACKAGE_FORMAT="debian"

# Prevent upstream auto-download in staging fork app/build.gradle
export CUYA_SKIP_UPSTREAM_BOOTSTRAP_DOWNLOAD="1"

echo "Loaded CUYA custom-prefix termux-packages build environment:"
echo "  TERMUX_APP__PACKAGE_NAME=$TERMUX_APP__PACKAGE_NAME"
echo "  TERMUX__ROOTFS=$TERMUX__ROOTFS"
echo "  TERMUX__PREFIX=$TERMUX__PREFIX"
echo "  TERMUX__HOME=$TERMUX__HOME"
