#!/usr/bin/env bash
# Runs the desktop game headless (Xvfb + Mesa llvmpipe), takes a screenshot after N seconds, exits.
#
# Usage: scripts/screenshot.sh <seconds> <out.png> [extra args...]
#   <seconds>   wall-clock seconds after create() finished. "2,5,8" takes several shots:
#               out-1.png, out-2.png, out-3.png
#   extra args  NAME=value      -> environment variable for the game (e.g. BLOCKCITY_AUTOPILOT=1)
#               -D... / -X...   -> JVM options
#               anything else   -> passed to Lwjgl3Launcher.main()
#
# Env: BLOCKCITY_WINDOW=WxH (default 1280x720), SKIP_BUILD=1 (reuse last build),
#      BLOCKCITY_TIMEOUT_EXTRA=seconds of slack for startup before the run is killed (default 90).
#      BLOCKCITY_AUTOPILOT and other BLOCKCITY_* variables are passed through to the game.
set -euo pipefail
source "$(dirname "${BASH_SOURCE[0]}")/common.sh"

if [ $# -lt 2 ]; then
    sed -n '2,16p' "$0" >&2
    exit 2
fi
SECS="$1"
OUT="$2"
shift 2
case "$OUT" in /*) ;; *) OUT="$PWD/$OUT" ;; esac
mkdir -p "$(dirname "$OUT")"

JVM_OPTS=()
PROG_ARGS=()
for a in "$@"; do
    case "$a" in
        -D*|-X*) JVM_OPTS+=("$a") ;;
        [A-Za-z_]*=*) export "${a?}" ;;
        *) PROG_ARGS+=("$a") ;;
    esac
done

if [ "${SKIP_BUILD:-0}" != 1 ]; then
    gradle_locked -q :lwjgl3:installDist
fi
INSTALL="$GAME_DIR/lwjgl3/build/install/BlockCity"
[ -x "$INSTALL/bin/BlockCity" ] || { echo "[shot] ERROR: desktop build missing ($INSTALL)" >&2; exit 1; }

# Run from a private copy so a parallel rebuild can't swap jars under the running game.
RUN_DIR="$(mktemp -d "${TMPDIR:-/tmp}/blockcity-run.XXXXXX")"
trap 'rm -rf "$RUN_DIR"' EXIT
cp -r "$INSTALL/." "$RUN_DIR/"

WINDOW="${BLOCKCITY_WINDOW:-1280x720}"
W="${WINDOW%x*}"
H="${WINDOW#*x}"
LAST="$(echo "$SECS" | tr ',' '\n' | sort -g | tail -1)"
LIMIT=$(awk -v l="$LAST" -v e="${BLOCKCITY_TIMEOUT_EXTRA:-90}" 'BEGIN { printf "%d", l + e }')

# remove stale output so success is unambiguous
if [[ "$SECS" == *,* ]]; then
    rm -f "${OUT%.*}"-[0-9]*."${OUT##*.}"
else
    rm -f "$OUT"
fi

WORKDIR="$GAME_DIR/assets"
[ -d "$WORKDIR" ] || WORKDIR="$GAME_DIR"
cd "$WORKDIR"

export LIBGL_ALWAYS_SOFTWARE=1
export GALLIUM_DRIVER="${GALLIUM_DRIVER:-llvmpipe}"
export BLOCKCITY_SCREENSHOT="$OUT"
export BLOCKCITY_SCREENSHOT_AFTER="$SECS"
export BLOCKCITY_WINDOW="$WINDOW"
export JAVA_OPTS="${JAVA_OPTS:-} ${JVM_OPTS[*]:-}"

echo "[shot] running game for ${SECS}s at ${W}x${H} (timeout ${LIMIT}s)..."
set +e
xvfb-run -a -s "-screen 0 ${W}x${H}x24 -nolisten tcp" \
    timeout -k 5 "$LIMIT" "$RUN_DIR/bin/BlockCity" ${PROG_ARGS[@]+"${PROG_ARGS[@]}"} 2>&1 \
    | grep -v -e '^Picked up ' -e 'ALSA lib' -e '^AL lib'
STATUS=${PIPESTATUS[0]}
set -e

if [[ "$SECS" == *,* ]]; then
    FILES=$(ls "${OUT%.*}"-[0-9]*."${OUT##*.}" 2>/dev/null || true)
else
    FILES=$( [ -f "$OUT" ] && echo "$OUT" || true )
fi
if [ -z "$FILES" ]; then
    if [ "$STATUS" = 124 ]; then
        echo "[shot] ERROR: game timed out after ${LIMIT}s without writing a screenshot" >&2
    else
        echo "[shot] ERROR: no screenshot written (exit status $STATUS)" >&2
    fi
    exit 1
fi
for f in $FILES; do echo "[shot] saved $f ($(stat -c %s "$f") bytes)"; done
[ "$STATUS" = 0 ] || echo "[shot] note: game exited with status $STATUS" >&2
exit 0
