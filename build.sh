#!/usr/bin/env bash
set -euo pipefail
command -v gradle >/dev/null || { echo 'Install Gradle 8.9'; exit 1; }
gradle --no-daemon assembleDebug
echo 'app/build/outputs/apk/debug/app-debug.apk'
