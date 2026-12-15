#!/usr/bin/env bash
# Fast compile check of all modules (core, desktop, android java) + core unit tests.
# Usage: scripts/build.sh [extra gradle args]
set -euo pipefail
source "$(dirname "${BASH_SOURCE[0]}")/common.sh"
gradle_locked :core:compileJava :core:test :lwjgl3:installDist :android:compileReleaseJavaWithJavac "$@"
echo "[build] OK"
