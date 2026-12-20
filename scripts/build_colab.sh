#!/usr/bin/env bash
set -euo pipefail
# Reproducible Google Colab / Linux build script for Nexora X
echo "=== Nexora X Android Build ==="
export JAVA_HOME="${JAVA_HOME:-$(dirname $(dirname $(readlink -f $(which javac))))}"
gradle :core:test :app:assembleDebug :app:lintDebug --no-daemon
mkdir -p /content 2>/dev/null || true
cp app/build/outputs/apk/debug/app-debug.apk output/Nexora-X.apk
echo "Built APK at output/Nexora-X.apk"
